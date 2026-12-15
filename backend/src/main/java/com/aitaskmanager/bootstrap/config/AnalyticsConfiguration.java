package com.aitaskmanager.bootstrap.config;

import com.aitaskmanager.application.analytics.AnalyticsQueryPort;
import com.aitaskmanager.application.analytics.AnalyticsService;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AnalyticsConfiguration {

    @Bean
    public AnalyticsService analyticsService(AnalyticsQueryPort queryPort, Clock clock) {
        return new AnalyticsService(queryPort, clock);
    }
}
