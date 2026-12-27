package com.localia.api.order.exception;

/** El pedido no se puede hacer tal como está: el cliente tiene que revisarlo. */
public class OrderConflictException extends RuntimeException {

    public OrderConflictException(String message) {
        super(message);
    }
}
