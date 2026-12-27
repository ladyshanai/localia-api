package com.localia.api.payment.dto;

/** @param authorizationUrl null si ya quedó conectado con la cuenta de prueba */
public record StartConnectionResponse(String authorizationUrl) {
}
