package com.sbms.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import com.sbms.service.TenantOwnershipService;
import com.sbms.service.MpesaService;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

@Configuration
public class SecurityConfig {

    @Bean
    SecretKey sbmsJwtSigningKey(@Value("${sbms.auth.jwt-secret:}") String encodedSecret) {
        if (encodedSecret == null || encodedSecret.isBlank()) {
            throw new IllegalStateException("SBMS_AUTH_JWT_SECRET must be configured before starting the backend");
        }
        final byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(encodedSecret.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("SBMS_AUTH_JWT_SECRET must be valid Base64", ex);
        }
        if (keyBytes.length < 32) {
            throw new IllegalStateException("SBMS_AUTH_JWT_SECRET must decode to at least 32 bytes");
        }
        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey sbmsJwtSigningKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(sbmsJwtSigningKey));
    }

    @Bean
    JwtDecoder jwtDecoder(
            SecretKey sbmsJwtSigningKey,
            @Value("${sbms.auth.issuer:sbms-api}") String issuer) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(sbmsJwtSigningKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        OAuth2TokenValidator<Jwt> issuerValidator = JwtValidators.createDefaultWithIssuer(issuer);
        OAuth2TokenValidator<Jwt> audienceValidator = jwt -> jwt.getAudience().contains("sbms-api")
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error(
                        "invalid_token", "Required audience is missing", null));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(issuerValidator, audienceValidator));
        return decoder;
    }

    @Bean
    JwtDecoder googleIdTokenDecoder(@Value("${sbms.auth.google-client-id:}") String clientId) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withJwkSetUri("https://www.googleapis.com/oauth2/v3/certs")
                .build();
        OAuth2TokenValidator<Jwt> timestampValidator = JwtValidators.createDefault();
        OAuth2TokenValidator<Jwt> googleIssuerValidator = jwt -> {
            String tokenIssuer = jwt.getIssuer() == null ? "" : jwt.getIssuer().toString();
            return ("accounts.google.com".equals(tokenIssuer) || "https://accounts.google.com".equals(tokenIssuer))
                    ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Invalid Google issuer", null));
        };
        OAuth2TokenValidator<Jwt> audienceValidator = jwt -> clientId != null && !clientId.isBlank()
                && jwt.getAudience().contains(clientId)
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Invalid Google audience", null));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                timestampValidator, googleIssuerValidator, audienceValidator));
        return decoder;
    }

    @Bean
    public SecurityFilterChain filterChain(
            HttpSecurity http,
            @Qualifier("jwtDecoder") JwtDecoder sbmsJwtDecoder,
            TenantOwnershipService tenantOwnershipService,
            MpesaService mpesaService) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(org.springframework.security.config.Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST,
                                "/api/auth/register", "/api/auth/login", "/api/auth/google", "/api/auth/google/register",
                                "/api/subshops/login", "/api/orders", "/payments/mpesa/stk-push").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/api/auth/health", "/api/orders/track", "/order", "/shop",
                                "/api/public/business/*/products", "/api/public/business/*/reviews",
                                "/api/public/products/*/business/*", "/payments/mpesa/stk-status").permitAll()
                        .requestMatchers(HttpMethod.PUT, "/api/orders/*/customer/confirm-received").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/orders/*/feedback").permitAll()
                        .requestMatchers(HttpMethod.POST, "/payments/mpesa/callback").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.decoder(sbmsJwtDecoder)));
        http.addFilterAfter(new BusinessScopeFilter(tenantOwnershipService, mpesaService), BearerTokenAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${sbms.cors.allowed-origins:http://localhost:3000}") java.util.List<String> allowedOrigins) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(java.util.List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(java.util.List.of("Authorization", "Content-Type", "Accept"));
        configuration.setAllowCredentials(false);
        configuration.setExposedHeaders(java.util.List.of("Content-Disposition"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
