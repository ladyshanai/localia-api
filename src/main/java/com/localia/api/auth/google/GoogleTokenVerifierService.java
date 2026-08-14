package com.localia.api.auth.google;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.localia.api.auth.exception.InvalidGoogleTokenException;
import org.springframework.stereotype.Service;
import java.security.GeneralSecurityException;

import java.io.IOException;

@Service
public class GoogleTokenVerifierService {

    private final GoogleIdTokenVerifier verifier;

    public GoogleTokenVerifierService(GoogleIdTokenVerifier verifier) {
        this.verifier = verifier;
    }

    public GoogleUserInfo verify(String credential) {
        try {
            GoogleIdToken idToken = verifier.verify(credential);

            if (idToken == null) {
                throw new InvalidGoogleTokenException(
                        "The Google credential is invalid or expired"
                );
            }

            GoogleIdToken.Payload payload = idToken.getPayload();

            String subject = payload.getSubject();
            String email = payload.getEmail();
            boolean emailVerified = Boolean.TRUE.equals(payload.getEmailVerified());
            String name = (String) payload.get("name");
            String pictureUrl = (String) payload.get("picture");

            if (subject == null || subject.isBlank()) {
                throw new InvalidGoogleTokenException(
                        "The Google credential does not contain a subject"
                );
            }

            if (email == null || email.isBlank()) {
                throw new InvalidGoogleTokenException(
                        "The Google credential does not contain an email"
                );
            }

            if (!emailVerified) {
                throw new InvalidGoogleTokenException(
                        "The Google email is not verified"
                );
            }

            return new GoogleUserInfo(
                    subject,
                    email,
                    true,
                    name,
                    pictureUrl
            );

        } catch (IOException | GeneralSecurityException exception) {
            throw new InvalidGoogleTokenException(
                    "The Google credential could not be verified",
                    exception
            );
        }
    }
}