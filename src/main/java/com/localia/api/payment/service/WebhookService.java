package com.localia.api.payment.service;

import com.localia.api.payment.config.MercadoPagoProperties;
import com.localia.api.payment.crypto.Hmac;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Avisos de Mercado Pago. Solo dicen qué cambió: el estado real se consulta siempre. */
@Service
public class WebhookService {

    private final PaymentService paymentService;
    private final PaymentAccountService accountService;
    private final String secret;

    public WebhookService(
            PaymentService paymentService,
            PaymentAccountService accountService,
            MercadoPagoProperties properties
    ) {
        this.paymentService = paymentService;
        this.accountService = accountService;
        this.secret = properties.webhookSecret();
    }

    public boolean isAuthentic(String signature, String requestId, String dataId) {
        if (!StringUtils.hasText(secret) || !StringUtils.hasText(signature)) {
            return false;
        }
        Map<String, String> parts = Arrays.stream(signature.split(","))
                .map(part -> part.split("=", 2))
                .filter(part -> part.length == 2)
                .collect(Collectors.toMap(part -> part[0].trim(), part -> part[1].trim(), (first, second) -> first));
        String timestamp = parts.get("ts");
        String expected = parts.get("v1");
        if (timestamp == null || expected == null) {
            return false;
        }

        // La documentación de Mercado Pago no aclara si el id se firma en minúsculas: valen las dos formas.
        return matches(expected, dataId, requestId, timestamp)
                || dataId != null && matches(expected, dataId.toLowerCase(Locale.ROOT), requestId, timestamp);
    }

    public void process(String type, String dataId, String mpUserId) {
        if ("order".equals(type) && dataId != null) {
            paymentService.checkByMpOrderId(dataId);
        } else if ("mp-connect".equals(type) && mpUserId != null) {
            accountService.checkAuthorization(mpUserId);
        }
    }

    private boolean matches(String expected, String dataId, String requestId, String timestamp) {
        String manifest = (dataId == null ? "" : "id:" + dataId + ";")
                + (requestId == null ? "" : "request-id:" + requestId + ";")
                + "ts:" + timestamp + ";";
        String actual = HexFormat.of().formatHex(Hmac.sha256(secret, manifest));
        return MessageDigest.isEqual(
                actual.getBytes(StandardCharsets.UTF_8), expected.getBytes(StandardCharsets.UTF_8));
    }
}
