package com.localia.api.publicmenu.dto;

/** @param acceptsOrders false si el local no puede cobrar: se ve el menú, pero no se puede pedir */
public record PublicTableResponse(String name, String businessSlug, boolean acceptsOrders) {
}
