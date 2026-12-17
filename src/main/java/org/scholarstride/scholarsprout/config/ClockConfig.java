package org.scholarstride.scholarsprout.config;

import java.time.Clock;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * The server clock for rules that depend on the calendar (points caps, docs#15) and on time passing (the forgetting
 * model, docs#34). Tests replace it. The dev profile alone may run it ahead by {@code scholarsprout.dev.clock-offset}
 * (an ISO-8601 or simple duration such as {@code P10D} or {@code 10d}) to show a skill turning Due and Rusty
 * (DECISIONS, M4 mastery, answer F); every other profile, production included, uses the real clock.
 */
@Configuration
class ClockConfig {

    private static final Logger log = LoggerFactory.getLogger(ClockConfig.class);

    @Bean
    @Profile("!dev")
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    @Profile("dev")
    Clock devClock(@Value("${scholarsprout.dev.clock-offset:PT0S}") Duration offset) {
        if (!offset.isZero()) {
            log.warn("Dev clock runs {} ahead of real time (scholarsprout.dev.clock-offset)", offset);
        }
        return Clock.offset(Clock.systemUTC(), offset);
    }
}
