package com.sbms.service;

import com.sbms.model.Business;
import com.sbms.dto.GoogleBusinessRegistrationRequest;
import com.sbms.repository.BusinessRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Service;
import java.util.Optional;

@Service
public class GoogleSignInService {
    private final JwtDecoder googleIdTokenDecoder;
    private final BusinessService businessService;
    private final BusinessRepository businessRepository;
    private final String clientId;

    public GoogleSignInService(
            @Qualifier("googleIdTokenDecoder") JwtDecoder googleIdTokenDecoder,
            BusinessService businessService,
            BusinessRepository businessRepository,
            @Value("${sbms.auth.google-client-id:}") String clientId) {
        this.googleIdTokenDecoder = googleIdTokenDecoder;
        this.businessService = businessService;
        this.businessRepository = businessRepository;
        this.clientId = clientId;
    }

    public Optional<Business> login(String idToken) {
        return businessRepository.findByEmailIgnoreCase(verifiedEmail(idToken));
    }

    public Business register(GoogleBusinessRegistrationRequest request) {
        if (request == null || blank(request.getBusinessName()) || blank(request.getPhone())
                || blank(request.getBusinessCategory()) || blank(request.getLocation())) {
            throw new IllegalArgumentException("Complete all required business details");
        }
        Jwt token = decode(request.getIdToken());
        return businessService.registerWithGoogle(
                verifiedEmail(token), token.getClaimAsString("name"), request.getBusinessName(),
                request.getPhone(), request.getBusinessCategory(), request.getLocation());
    }

    private String verifiedEmail(String idToken) {
        return verifiedEmail(decode(idToken));
    }

    private String verifiedEmail(Jwt token) {
        String email = token.getClaimAsString("email");
        Boolean emailVerified = token.getClaimAsBoolean("email_verified");
        String hostedDomain = token.getClaimAsString("hd");
        boolean googleControlsEmail = email != null
                && (email.toLowerCase().endsWith("@gmail.com") || (hostedDomain != null && !hostedDomain.isBlank()));
        if (!Boolean.TRUE.equals(emailVerified) || !googleControlsEmail) {
            throw new IllegalArgumentException("This Google account cannot be used to sign in to SBMS");
        }
        return email;
    }

    private Jwt decode(String idToken) {
        if (clientId == null || clientId.isBlank()) {
            throw new IllegalStateException("Google sign-in is not configured");
        }
        if (idToken == null || idToken.isBlank()) {
            throw new IllegalArgumentException("Google ID token is required");
        }
        return googleIdTokenDecoder.decode(idToken);
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
