package com.localia.api.order.exception;

public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException() {
        super("Pedido no encontrado.");
    }
}
