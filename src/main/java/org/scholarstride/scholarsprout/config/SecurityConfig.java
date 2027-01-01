package org.scholarstride.scholarsprout.config;

import java.util.List;

import jakarta.servlet.DispatcherType;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.SupplierJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * The API is a stateless OAuth2 resource server. Tokens come from Keycloak:
 * the {@code scholarsprout-dev} realm in development and, for the pilot (docs#45), in production too.
 * Each environment trusts only its configured realm (issuer) and the {@code scholarsprout-api} audience.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, JwtAuthenticationConverter jwtAuthenticationConverter)
            throws Exception {
        http
            .csrf(csrf -> csrf.disable()) // no cookies or sessions: bearer tokens only
            .cors(Customizer.withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // The container forwards errors (e.g. a 404 from a controller) to /error; without this,
                // denyAll below turns every error status into 403 (docs#47). Direct requests to /error stay denied.
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                .requestMatchers("/openapi/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/media/*").permitAll()
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/v1/me/skills", "/api/v1/me/points", "/api/v1/me/reward", "/api/v1/me/mastery",
                    "/api/v1/me/placement", "/api/v1/placement", "/api/v1/me/powerups",
                    "/api/v1/me/exam-seasons", "/api/v1/me/carry-over",
                    "/api/v1/me/missions", "/api/v1/me/missions/**", "/api/v1/me/lessons/**",
                    "/api/v1/me/passages", "/api/v1/me/passages/**",
                    "/api/v1/me/subjects/**", "/api/v1/me/topics/**",
                    "/api/v1/me/books", "/api/v1/me/books/**").hasRole("STUDENT")
                .requestMatchers("/api/v1/sessions", "/api/v1/sessions/**").hasRole("STUDENT")
                .requestMatchers("/api/v1/children", "/api/v1/children/**").hasRole("PARENT")
                .requestMatchers("/api/**").authenticated()
                .anyRequest().denyAll())
            .oauth2ResourceServer(oauth -> oauth
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));
        return http.build();
    }

    /**
     * Built lazily so the API starts (and tests run) without contacting Keycloak.
     * Validates signature, expiry, issuer and audience.
     */
    @Bean
    JwtDecoder jwtDecoder(@Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuerUri,
                          ScholarSproutSecurityProperties properties) {
        return new SupplierJwtDecoder(() -> {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withIssuerLocation(issuerUri).build();
            OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuerUri),
                audienceValidator(properties.audience()));
            decoder.setJwtValidator(validator);
            return decoder;
        });
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new KeycloakRealmRoleConverter());
        converter.setPrincipalClaimName("sub"); // users are matched by sub, never by email
        return converter;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(ScholarSproutSecurityProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.allowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Client", "Idempotency-Key"));
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }

    static OAuth2TokenValidator<Jwt> audienceValidator(String audience) {
        OAuth2Error missingAudience = new OAuth2Error("invalid_token",
            "The token is not meant for this API (audience " + audience + " missing)", null);
        return jwt -> jwt.getAudience() != null && jwt.getAudience().contains(audience)
            ? OAuth2TokenValidatorResult.success()
            : OAuth2TokenValidatorResult.failure(missingAudience);
    }
}
