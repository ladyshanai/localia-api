package com.localia.api.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * @param expectedTotal el total que vio el cliente. No se usa para cobrar: si no coincide con el
 *                      calculado, el pedido se rechaza para que confirme el precio nuevo.
 */
public record CreateOrderRequest(
        @NotNull UUID requestId,
        @NotNull BigDecimal expectedTotal,
        @NotEmpty @Size(max = 50) List<@NotNull @Valid OrderLineRequest> lines
) {
}
