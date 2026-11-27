package com.sbms.service;

import com.sbms.model.Business;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Service;

@Service
public class GoogleSignInService {
    private final JwtDecoder googleIdTokenDecoder;
    private final BusinessService businessService;
    private final String clientId;

    public GoogleSignInService(
            @Qualifier("googleIdTokenDecoder") JwtDecoder googleIdTokenDecoder,
            BusinessService businessService,
            @Value("${sbms.auth.google-client-id:}") String clientId) {
        this.googleIdTokenDecoder = googleIdTokenDecoder;
        this.businessService = businessService;
        this.clientId = clientId;
    }

    public Business login(String idToken) {
        if (clientId == null || clientId.isBlank()) {
            throw new IllegalStateException("Google sign-in is not configured");
        }
        if (idToken == null || idToken.isBlank()) {
            throw new IllegalArgumentException("Google ID token is required");
        }

        Jwt token = googleIdTokenDecoder.decode(idToken);
        String email = token.getClaimAsString("email");
        Boolean emailVerified = token.getClaimAsBoolean("email_verified");
        String hostedDomain = token.getClaimAsString("hd");
        boolean googleControlsEmail = email != null
                && (email.toLowerCase().endsWith("@gmail.com") || (hostedDomain != null && !hostedDomain.isBlank()));
        if (!Boolean.TRUE.equals(emailVerified) || !googleControlsEmail) {
            throw new IllegalArgumentException("This Google account cannot be used to sign in to SBMS");
        }
        return businessService.loginWithGoogleEmail(email);
    }
}
