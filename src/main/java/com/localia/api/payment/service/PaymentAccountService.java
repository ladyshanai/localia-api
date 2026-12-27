package com.localia.api.payment.service;

import com.localia.api.business.entity.Business;
import com.localia.api.payment.client.MercadoPagoClient;
import com.localia.api.payment.client.MercadoPagoException;
import com.localia.api.payment.client.MercadoPagoToken;
import com.localia.api.payment.config.MercadoPagoProperties;
import com.localia.api.payment.crypto.Hmac;
import com.localia.api.payment.crypto.TokenCipher;
import com.localia.api.payment.dto.PaymentSettingsResponse;
import com.localia.api.payment.entity.PaymentAccount;
import com.localia.api.payment.exception.PaymentConflictException;
import com.localia.api.payment.repository.PaymentAccountRepository;
import com.localia.api.team.service.BusinessAccessService;
import com.localia.api.user.entity.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.UUID;
import java.util.function.Function;

/** Conexión de los locales con Mercado Pago. Los tokens solo se descifran acá, justo antes de usarlos. */
@Service
public class PaymentAccountService {

    private static final Logger log = LoggerFactory.getLogger(PaymentAccountService.class);
    private static final Duration STATE_DURATION = Duration.ofMinutes(15);
    private static final Duration TEST_TOKEN_DURATION = Duration.ofDays(180);
    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

    private final PaymentAccountRepository accountRepository;
    private final BusinessAccessService accessService;
    private final TrialService trialService;
    private final MercadoPagoClient client;
    private final MercadoPagoProperties properties;
    private final TokenCipher cipher;
    private final EntityManager entityManager;
    private final TransactionTemplate transaction;

    public PaymentAccountService(
            PaymentAccountRepository accountRepository,
            BusinessAccessService accessService,
            TrialService trialService,
            MercadoPagoClient client,
            MercadoPagoProperties properties,
            TokenCipher cipher,
            EntityManager entityManager,
            TransactionTemplate transaction
    ) {
        this.accountRepository = accountRepository;
        this.accessService = accessService;
        this.trialService = trialService;
        this.client = client;
        this.properties = properties;
        this.cipher = cipher;
        this.entityManager = entityManager;
        this.transaction = transaction;
    }

    @Transactional(readOnly = true)
    public PaymentSettingsResponse getSettings(User user, Long businessId) {
        Business business = accessService.requireOwner(user, businessId);
        PaymentAccount account = business.getPaymentAccount();

        return new PaymentSettingsResponse(
                properties.canConnect(),
                properties.isTestMode(),
                account != null,
                business.acceptsOrders(),
                account != null && account.needsReconnection(),
                trialService.findEnd(business).orElse(null),
                business.getCommissionPercent()
        );
    }

    /** Devuelve la página donde el dueño autoriza a Localia; null si quedó conectado con la cuenta de prueba. */
    public String startConnection(User user, Long businessId) {
        accessService.requireOwner(user, businessId);
        if (!properties.canConnect()) {
            throw new PaymentConflictException("La conexión con Mercado Pago todavía no está disponible.");
        }

        if (properties.isTestMode()) {
            String token = properties.testAccessToken();
            link(user, businessId, new MercadoPagoToken(
                    token, null, TEST_TOKEN_DURATION.toSeconds(), client.getUserId(token)));
            return null;
        }

        String payload = "%d.%d.%d.%s".formatted(
                businessId, user.getId(), Instant.now().plus(STATE_DURATION).getEpochSecond(), UUID.randomUUID());
        return UriComponentsBuilder.fromUriString(properties.authorizationUrl())
                .queryParam("client_id", properties.clientId())
                .queryParam("response_type", "code")
                .queryParam("platform_id", "mp")
                .queryParam("state", payload + "." + sign("state", payload))
                .queryParam("redirect_uri", "{redirectUri}")
                .queryParam("code_challenge", challenge(sign("pkce", payload)))
                .queryParam("code_challenge_method", "S256")
                .encode()
                .buildAndExpand(properties.redirectUri())
                .toUriString();
    }

    /** Termina la conexión cuando el dueño vuelve de Mercado Pago. Devuelve el local conectado. */
    public Long finishConnection(User user, String code, String state) {
        int end = state.lastIndexOf('.');
        String payload = end < 0 ? "" : state.substring(0, end);
        if (!properties.canConnect() || properties.isTestMode()
                || !MessageDigest.isEqual(bytes(sign("state", payload)), bytes(state.substring(end + 1)))) {
            throw invalidConnection();
        }

        String[] parts = payload.split("\\.");
        Long businessId = Long.valueOf(parts[0]);
        if (!user.getId().equals(Long.valueOf(parts[1]))
                || Instant.now().getEpochSecond() > Long.parseLong(parts[2])) {
            throw invalidConnection();
        }

        accessService.requireOwner(user, businessId);
        try {
            link(user, businessId, client.exchangeCode(code, sign("pkce", payload)));
        } catch (MercadoPagoException e) {
            if (!e.isRejection()) {
                throw e;
            }
            log.warn("Mercado Pago no aceptó la conexión del local {}: {}", businessId, e.getMessage());
            throw invalidConnection();
        }
        return businessId;
    }

    /** El permiso queda guardado para poder reembolsar lo ya cobrado. */
    @Transactional
    public void disconnect(User user, Long businessId) {
        accessService.requireOwner(user, businessId).disconnectPayments();
    }

    /** Llama a Mercado Pago en nombre de la cuenta. Nunca dentro de una transacción. */
    <T> T call(Long accountId, Function<String, T> request) {
        String encrypted = accountRepository.findById(accountId).orElseThrow().getAccessToken();
        try {
            return request.apply(cipher.decrypt(encrypted));
        } catch (MercadoPagoException e) {
            if (e.isUnauthorized()) {
                transaction.executeWithoutResult(status -> {
                    PaymentAccount account = lock(accountId);
                    // Si mientras tanto se renovó, el rechazo era del token anterior.
                    if (account.getAccessToken().equals(encrypted)) {
                        account.revoke();
                        log.warn("La cuenta de Mercado Pago {} ya no autoriza a Localia", accountId);
                    }
                });
            }
            throw e;
        }
    }

    /** Mercado Pago avisó un cambio en la autorización de una cuenta: se comprueba si sigue vigente. */
    void checkAuthorization(String mpUserId) {
        accountRepository.findByMpUserId(mpUserId).ifPresent(account -> {
            try {
                call(account.getId(), client::getUserId);
            } catch (MercadoPagoException e) {
                if (!e.isUnauthorized()) {
                    throw e;
                }
            }
        });
    }

    /** Los tokens duran 180 días: se renuevan un mes antes, con margen para reintentar. */
    void renewTokens() {
        for (Long id : accountRepository.findRenewableIds(OffsetDateTime.now().plusDays(30))) {
            try {
                transaction.executeWithoutResult(status -> renew(id));
            } catch (RuntimeException e) {
                log.warn("No se pudo renovar la cuenta de Mercado Pago {}: {}", id, e.getMessage());
            }
        }
    }

    /** Con la fila bloqueada: el permiso de renovación sirve una sola vez. */
    private void renew(Long id) {
        PaymentAccount account = lock(id);
        if (account.getRefreshToken() == null || account.getExpiresAt().isAfter(OffsetDateTime.now().plusDays(30))) {
            return;
        }
        try {
            authorize(account, client.refresh(cipher.decrypt(account.getRefreshToken())));
        } catch (MercadoPagoException e) {
            if (!e.isRejection()) {
                throw e;
            }
            account.failRenewal();
            log.warn("Mercado Pago rechazó la renovación de la cuenta {}: {}", id, e.getMessage());
        }
    }

    private void link(User user, Long businessId, MercadoPagoToken token) {
        try {
            transaction.executeWithoutResult(status -> {
                Business business = accessService.requireOwner(user, businessId);
                PaymentAccount account = accountRepository.findByMpUserId(token.userId())
                        .map(existing -> lock(existing.getId()))
                        .orElseGet(() -> new PaymentAccount(token.userId()));
                authorize(account, token);
                business.connect(accountRepository.save(account));
                trialService.register(business, account);
            });
        } catch (DataIntegrityViolationException e) {
            // Dos conexiones de la misma cuenta a la vez.
            throw new PaymentConflictException("No pudimos completar la conexión. Intentá de nuevo.");
        }
    }

    private void authorize(PaymentAccount account, MercadoPagoToken token) {
        account.authorize(
                cipher.encrypt(token.accessToken()),
                token.refreshToken() == null ? null : cipher.encrypt(token.refreshToken()),
                OffsetDateTime.now().plusSeconds(token.expiresInSeconds())
        );
    }

    private PaymentAccount lock(Long id) {
        PaymentAccount account = accountRepository.findById(id).orElseThrow();
        entityManager.refresh(account, LockModeType.PESSIMISTIC_WRITE);
        return account;
    }

    private PaymentConflictException invalidConnection() {
        return new PaymentConflictException("La conexión con Mercado Pago no es válida o venció. Volvé a intentarlo.");
    }

    private String sign(String purpose, String payload) {
        return BASE64_URL.encodeToString(Hmac.sha256(properties.encryptionKey(), purpose + ":" + payload));
    }

    private String challenge(String verifier) {
        try {
            return BASE64_URL.encodeToString(MessageDigest.getInstance("SHA-256").digest(bytes(verifier)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
