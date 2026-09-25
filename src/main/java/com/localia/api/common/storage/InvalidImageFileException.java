package com.localia.api.common.storage;

/**
 * Thrown when an uploaded image fails validation (wrong type, empty file,
 * or exceeds the allowed size).
 */
public class InvalidImageFileException extends RuntimeException {

    public InvalidImageFileException(String message) {
        super(message);
    }
}
