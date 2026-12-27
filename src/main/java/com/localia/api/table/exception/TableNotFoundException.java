package com.localia.api.table.exception;

public class TableNotFoundException extends RuntimeException {

    public TableNotFoundException() {
        super("Mesa no encontrada.");
    }
}
