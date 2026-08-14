package com.localia.api.auth.exception;

public class UserDisabledException extends RuntimeException {

    public UserDisabledException() {
        super("The user account is disabled");
    }
}
