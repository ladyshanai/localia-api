package com.localia.api.payment.service;

import com.localia.api.business.entity.Business;
import com.localia.api.payment.config.MercadoPagoProperties;
import com.localia.api.payment.crypto.Hmac;
import com.localia.api.payment.entity.PaymentAccount;
import com.localia.api.payment.entity.TrialGrant;
import com.localia.api.payment.entity.TrialIdentity;
import com.localia.api.payment.repository.TrialIdentityRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/** Prueba sin comisión: una sola por dueño y por cuenta de Mercado Pago, aunque se den de baja y vuelvan. */
@Service
public class TrialService {

    private static final int TRIAL_MONTHS = 2;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final TrialIdentityRepository identityRepository;
    private final String key;

    public TrialService(TrialIdentityRepository identityRepository, MercadoPagoProperties properties) {
        this.identityRepository = identityRepository;
        this.key = properties.trialKey();
    }

    /**
     * Empieza la prueba si ni el dueño ni la cuenta tuvieron una. Si alguno ya la usó, el otro queda
     * asociado a esa misma, para que no pueda estrenar otra más adelante.
     */
    void register(Business business, PaymentAccount account) {
        List<String> fingerprints = fingerprints(business, account);
        List<TrialIdentity> known = identityRepository.findAllByFingerprintIn(fingerprints);

        OffsetDateTime now = OffsetDateTime.now();
        TrialGrant grant = earliest(known).orElseGet(() -> new TrialGrant(now, now.plusMonths(TRIAL_MONTHS)));

        fingerprints.stream()
                .filter(fingerprint -> known.stream().noneMatch(it -> it.getFingerprint().equals(fingerprint)))
                .forEach(fingerprint -> identityRepository.save(new TrialIdentity(grant, fingerprint)));
    }

    /** Vacío si todavía no empezó. */
    Optional<OffsetDateTime> findEnd(Business business) {
        if (!StringUtils.hasText(key)) {
            return Optional.empty();
        }
        return earliest(identityRepository.findAllByFingerprintIn(
                fingerprints(business, business.getPaymentAccount()))).map(TrialGrant::getEndsAt);
    }

    /** Comisión en pesos de un pago que se crea ahora. */
    BigDecimal feeFor(Business business, BigDecimal amount) {
        boolean onTrial = findEnd(business).filter(OffsetDateTime.now()::isBefore).isPresent();
        return onTrial
                ? BigDecimal.ZERO
                : amount.multiply(business.getCommissionPercent()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    private Optional<TrialGrant> earliest(List<TrialIdentity> identities) {
        return identities.stream().map(TrialIdentity::getGrant).min(Comparator.comparing(TrialGrant::getEndsAt));
    }

    private List<String> fingerprints(Business business, PaymentAccount account) {
        List<String> result = new ArrayList<>();
        result.add(fingerprint("google:" + business.getOwner().getGoogleSub()));
        if (account != null) {
            result.add(fingerprint("mercadopago:" + account.getMpUserId()));
        }
        return result;
    }

    private String fingerprint(String identity) {
        return HexFormat.of().formatHex(Hmac.sha256(key, identity));
    }
}
