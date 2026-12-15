package com.aitaskmanager.bootstrap.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Provides UTC system clock and scheduling infrastructure.
 */
@Configuration
@EnableScheduling
public class AppClockConfiguration {

    @Bean
    public Clock appClock() {
        return Clock.systemUTC();
    }
}
