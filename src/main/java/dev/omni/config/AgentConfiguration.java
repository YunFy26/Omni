package dev.omni.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AgentConfiguration {

    @Bean
    Clock systemClock() {
        return Clock.systemDefaultZone();
    }
}
