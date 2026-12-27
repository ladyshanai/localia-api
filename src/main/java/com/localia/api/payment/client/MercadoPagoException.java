package com.localia.api.payment.client;

/** El mensaje es técnico y nunca incluye credenciales. */
public class MercadoPagoException extends RuntimeException {

    /** 0 si no hubo respuesta. */
    private final int status;
    private final String code;

    public MercadoPagoException(int status, String code) {
        super("respuesta " + status + (code == null ? "" : " (" + code + ")"));
        this.status = status;
        this.code = code;
    }

    /** Un rechazo definitivo: repetir el mismo pedido no cambia el resultado. */
    public boolean isRejection() {
        return status >= 400 && status < 500 && status != 408 && status != 429;
    }

    public boolean isUnauthorized() {
        return status == 401;
    }

    public boolean hasCode(String expected) {
        return expected.equals(code);
    }
}
