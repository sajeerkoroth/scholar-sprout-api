package org.scholarstride.scholarsprout.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Security settings that differ per environment.
 *
 * @param audience       the value every access token's {@code aud} claim must contain
 * @param allowedOrigins browser origins allowed by CORS (the web app only; native apps need none)
 */
@ConfigurationProperties(prefix = "scholarsprout.security")
public record ScholarSproutSecurityProperties(String audience, List<String> allowedOrigins) {

    public ScholarSproutSecurityProperties {
        if (audience == null || audience.isBlank()) {
            audience = "scholarsprout-api";
        }
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
    }
}
