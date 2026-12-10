package com.example.creditpayment.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.creditpayment.application.usecase.RateLimiter;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    @Test
    void neverExceedsConfiguredRate() {
        RateLimiter limiter = new RateLimiter(100);
        long start = System.nanoTime();

        for (int i = 0; i < 31; i++) {
            limiter.acquire();
        }

        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        assertThat(elapsedMs).isGreaterThanOrEqualTo(290);
    }
}
