package com.localia.api.payment.client;

/** @param refreshToken null si Mercado Pago no dio permiso para renovar */
public record MercadoPagoToken(String accessToken, String refreshToken, long expiresInSeconds, String userId) {

    /** Sin los tokens, para que nunca terminen en un registro. */
    @Override
    public String toString() {
        return "MercadoPagoToken[userId=" + userId + "]";
    }
}
