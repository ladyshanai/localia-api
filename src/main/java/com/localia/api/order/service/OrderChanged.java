package com.localia.api.order.service;

import com.localia.api.order.entity.CustomerOrder;

/** Cambió algo de un pedido que se ve en la pantalla del local. */
public record OrderChanged(Long businessId) {

    public static OrderChanged of(CustomerOrder order) {
        return new OrderChanged(order.getBusiness().getId());
    }
}
