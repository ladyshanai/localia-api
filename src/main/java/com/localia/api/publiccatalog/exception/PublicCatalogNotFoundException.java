package com.localia.api.publiccatalog.exception;

public class PublicCatalogNotFoundException extends RuntimeException {

    public PublicCatalogNotFoundException() {
        super("Catalog not found");
    }
}
