package org.scholarstride.scholarsprout.reward;

import java.time.Duration;
import java.time.Instant;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

/**
 * Changing a reward or deciding on a week needs a recent sign-in (docs#159), so a child who picks up the parent's open
 * device cannot do it. Keycloak keeps {@code auth_time} when it renews a token, so only a real sign-in moves it. A token
 * without it counts as not recent.
 */
final class FreshSignIn {

    static final Duration MAX_AGE = Duration.ofMinutes(5);

    private FreshSignIn() {
    }

    /** On the real clock, not the rules' clock: the token's times come from Keycloak. */
    static boolean isFresh(Jwt jwt) {
        Instant signedIn = jwt.getClaimAsInstant("auth_time");
        return signedIn != null && signedIn.isAfter(Instant.now().minus(MAX_AGE));
    }

    static void require(Jwt jwt) {
        if (!isFresh(jwt)) {
            throw new SignInAgain();
        }
    }

    /** 401 as RFC 9470 (OAuth 2.0 step-up authentication) describes it. */
    static final class SignInAgain extends ResponseStatusException {

        SignInAgain() {
            super(HttpStatus.UNAUTHORIZED, "Sign in again to change rewards");
        }

        @Override
        public HttpHeaders getHeaders() {
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"insufficient_user_authentication\", "
                + "error_description=\"Sign in again to change rewards\", max_age=\"" + MAX_AGE.toSeconds() + "\"");
            return headers;
        }
    }
}
