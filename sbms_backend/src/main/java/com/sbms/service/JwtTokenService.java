package com.sbms.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class JwtTokenService {
    private final JwtEncoder encoder;
    private final String issuer;
    private final long tokenMinutes;

    public JwtTokenService(
            JwtEncoder encoder,
            @Value("${sbms.auth.issuer:sbms-api}") String issuer,
            @Value("${sbms.auth.access-token-minutes:60}") long tokenMinutes) {
        this.encoder = encoder;
        this.issuer = issuer;
        this.tokenMinutes = Math.max(5, Math.min(tokenMinutes, 120));
    }

    public String issueBusinessToken(Long businessId) {
        return issueToken(businessId, businessId, "OWNER");
    }

    public String issueSubshopToken(Long businessId, Long employeeId) {
        return issueToken(businessId, employeeId, "SUBSHOP");
    }

    private String issueToken(Long businessId, Long actorId, String role) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(String.valueOf(businessId))
                .audience(List.of("sbms-api"))
                .issuedAt(now)
                .expiresAt(now.plus(tokenMinutes, ChronoUnit.MINUTES))
                .claim("businessId", businessId)
                .claim("actorId", actorId)
                .claim("role", role)
                .build();
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).type("JWT").build(), claims)).getTokenValue();
    }
}
