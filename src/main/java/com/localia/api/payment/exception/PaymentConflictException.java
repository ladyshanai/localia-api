package com.localia.api.payment.exception;

/** La operación no se puede hacer en el estado actual. El mensaje se muestra al usuario. */
public class PaymentConflictException extends RuntimeException {

    public PaymentConflictException(String message) {
        super(message);
    }
}
