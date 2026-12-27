package com.localia.api.order.dto;

import com.localia.api.order.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;

/** @param from el estado que se ve en la pantalla: si ya no es ese, otra persona lo cambió antes */
public record ChangeOrderStatusRequest(@NotNull OrderStatus from, @NotNull OrderStatus to) {
}
