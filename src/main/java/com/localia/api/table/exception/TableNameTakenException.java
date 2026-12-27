package com.localia.api.table.exception;

public class TableNameTakenException extends RuntimeException {

    public TableNameTakenException(String name) {
        super("Ya hay una mesa llamada \"" + name + "\".");
    }
}
