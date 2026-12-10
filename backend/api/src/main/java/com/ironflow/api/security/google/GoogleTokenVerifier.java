package com.ironflow.api.security.google;

/**
 * Turns a Google ID token into a verified identity. An interface so tests can replace it
 * without calling Google's servers.
 */
public interface GoogleTokenVerifier {

    /**
     * @throws com.ironflow.api.exception.InvalidGoogleTokenException if the token is not valid for this app
     * @throws com.ironflow.api.exception.GoogleSignInUnavailableException if Google sign-in is not configured
     *         or Google's signing keys cannot be reached
     */
    GoogleIdentity verify(String idToken);
}
