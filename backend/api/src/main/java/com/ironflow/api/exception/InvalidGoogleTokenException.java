package com.ironflow.api.exception;

/** The Google ID token is missing, malformed, expired, for another client, or its e-mail is unverified. */
public class InvalidGoogleTokenException extends RuntimeException {
    public InvalidGoogleTokenException(String message) {
        super(message);
    }
}
