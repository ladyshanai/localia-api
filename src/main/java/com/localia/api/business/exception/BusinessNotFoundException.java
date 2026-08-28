package com.localia.api.business.exception;

public class BusinessNotFoundException extends RuntimeException {

    public BusinessNotFoundException(Long businessId) {
        super("Business not found with id " + businessId);
    }
}
