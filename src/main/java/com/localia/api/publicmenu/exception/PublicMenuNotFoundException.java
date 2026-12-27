package com.localia.api.publicmenu.exception;

public class PublicMenuNotFoundException extends RuntimeException {

    public PublicMenuNotFoundException() {
        super("Menú no encontrado.");
    }
}
