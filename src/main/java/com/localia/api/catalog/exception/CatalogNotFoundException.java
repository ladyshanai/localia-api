package com.localia.api.catalog.exception;

public class CatalogNotFoundException extends RuntimeException {

    public CatalogNotFoundException(Long catalogId) {
        super("Catalog not found with id " + catalogId);
    }
}
