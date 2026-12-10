package com.ironflow.api.security.google;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.ironflow.api.exception.GoogleSignInUnavailableException;
import com.ironflow.api.exception.InvalidGoogleTokenException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Collections;

/**
 * Verifies the ID token's signature (Google's public keys, cached by the library), issuer,
 * expiry and that its audience is OUR client id, so tokens minted for other apps are rejected.
 */
@Service
public class GoogleIdTokenVerifierService implements GoogleTokenVerifier {

    private final String clientId;
    private volatile GoogleIdTokenVerifier verifier;

    public GoogleIdTokenVerifierService(@Value("${google.client-id:}") String clientId) {
        this.clientId = clientId == null ? "" : clientId.trim();
    }

    @Override
    public GoogleIdentity verify(String idToken) {
        if (clientId.isEmpty()) {
            throw new GoogleSignInUnavailableException("Google sign-in is not configured on this server");
        }
        if (idToken == null || idToken.isBlank()) {
            throw new InvalidGoogleTokenException("Missing Google ID token");
        }

        GoogleIdToken token;
        try {
            token = verifier().verify(idToken);
        } catch (IOException e) {
            throw new GoogleSignInUnavailableException("Could not reach Google to verify the token", e);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new InvalidGoogleTokenException("Invalid Google ID token");
        }
        if (token == null) {
            throw new InvalidGoogleTokenException("Invalid Google ID token");
        }

        GoogleIdToken.Payload payload = token.getPayload();
        String name = payload.get("name") instanceof String n ? n : null;
        return new GoogleIdentity(
                payload.getSubject(),
                payload.getEmail(),
                Boolean.TRUE.equals(payload.getEmailVerified()),
                name);
    }

    private GoogleIdTokenVerifier verifier() {
        GoogleIdTokenVerifier local = verifier;
        if (local == null) {
            synchronized (this) {
                if (verifier == null) {
                    verifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                            .setAudience(Collections.singletonList(clientId))
                            .build();
                }
                local = verifier;
            }
        }
        return local;
    }
}
