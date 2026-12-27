package com.localia.api.payment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.StringUtils;

/**
 * Todo es opcional para que la API arranque sin Mercado Pago: en ese caso nadie puede conectar su cuenta.
 *
 * @param encryptionKey   32 bytes en Base64. Cifra los tokens: si se pierde, los locales tienen que reconectar
 * @param trialKey        clave de las huellas del modo prueba. No se puede cambiar: olvidaría quién ya la usó
 * @param testAccessToken solo para desarrollo: cobra con esa cuenta de prueba, sin que el local autorice la suya
 */
@ConfigurationProperties(prefix = "app.mercadopago")
public record MercadoPagoProperties(
        @DefaultValue("https://api.mercadopago.com") String apiUrl,
        @DefaultValue("https://auth.mercadopago.com/authorization") String authorizationUrl,
        String clientId,
        String clientSecret,
        String redirectUri,
        String webhookSecret,
        String encryptionKey,
        String trialKey,
        String testAccessToken
) {

    public MercadoPagoProperties {
        if (StringUtils.hasText(testAccessToken) && StringUtils.hasText(clientSecret)) {
            throw new IllegalArgumentException(
                    "MP_TEST_ACCESS_TOKEN es solo para desarrollo: no puede estar junto con MP_CLIENT_SECRET.");
        }
    }

    public boolean isTestMode() {
        return StringUtils.hasText(testAccessToken);
    }

    public boolean canConnect() {
        return StringUtils.hasText(encryptionKey) && StringUtils.hasText(trialKey)
                && (isTestMode() || StringUtils.hasText(clientId) && StringUtils.hasText(clientSecret)
                && StringUtils.hasText(redirectUri) && StringUtils.hasText(webhookSecret));
    }

    @Override
    public String toString() {
        return "MercadoPagoProperties";
    }
}
