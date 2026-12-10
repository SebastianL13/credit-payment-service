package com.example.creditpayment.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({SecurityProperties.class, LedgerProperties.class})
public class AppConfig {

    /** Business day boundary for the bank (Colombia, UTC-5, no DST). */
    public static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Bogota");

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
