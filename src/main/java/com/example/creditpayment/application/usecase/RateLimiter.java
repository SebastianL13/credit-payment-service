package com.example.creditpayment.application.usecase;

import java.util.concurrent.locks.LockSupport;

/** Spaces calls evenly so the outgoing rate never exceeds the provider limit (50/s) regardless of thread count. */
public class RateLimiter {

    private final long intervalNanos;
    private long nextSlot = System.nanoTime();

    public RateLimiter(int permitsPerSecond) {
        this.intervalNanos = 1_000_000_000L / permitsPerSecond;
    }

    public void acquire() {
        long wait;
        synchronized (this) {
            long now = System.nanoTime();
            long slot = Math.max(nextSlot, now);
            nextSlot = slot + intervalNanos;
            wait = slot - now;
        }
        if (wait > 0) {
            LockSupport.parkNanos(wait);
        }
    }
}
