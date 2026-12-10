package com.ironflow.api.exception;

/** Google sign-in is not configured (GOOGLE_CLIENT_ID empty) or Google's keys could not be fetched. */
public class GoogleSignInUnavailableException extends RuntimeException {
    public GoogleSignInUnavailableException(String message) {
        super(message);
    }

    public GoogleSignInUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
