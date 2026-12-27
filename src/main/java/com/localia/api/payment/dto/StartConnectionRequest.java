package com.localia.api.payment.dto;

import jakarta.validation.constraints.AssertTrue;

/** @param acceptsCommission el dueño leyó y aceptó la comisión que empieza al terminar la prueba */
public record StartConnectionRequest(@AssertTrue boolean acceptsCommission) {
}
