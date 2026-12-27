package com.localia.api.team.exception;

public class BusinessAccessDeniedException extends RuntimeException {

    public BusinessAccessDeniedException() {
        super("No tenés permiso para hacer esto en este negocio.");
    }
}
