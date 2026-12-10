package com.example.creditpayment.application.usecase;

import com.example.creditpayment.application.port.LedgerGateway;
import com.example.creditpayment.application.port.LedgerGateway.LedgerRejectedException;
import com.example.creditpayment.application.port.LedgerGateway.LedgerUnavailableException;
import com.example.creditpayment.application.port.LedgerOutbox;
import com.example.creditpayment.application.port.LedgerOutbox.Message;
import com.example.creditpayment.config.AppConfig;
import com.example.creditpayment.config.LedgerProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Drains the outbox outside any database transaction. LedgerCentral creates a new movement on every POST and has no
 * idempotency key, so any attempt after the first one asks the provider whether the movement already exists
 * before posting again.
 */
@Slf4j
@Service
public class LedgerDispatcher {

    private static final LocalTime MAINTENANCE_END = LocalTime.of(0, 30);

    private final LedgerGateway ledger;
    private final LedgerOutbox outbox;
    private final LedgerProperties properties;
    private final Clock clock;
    private final RateLimiter limiter;

    public LedgerDispatcher(LedgerGateway ledger, LedgerOutbox outbox, LedgerProperties properties, Clock clock) {
        this.ledger = ledger;
        this.outbox = outbox;
        this.properties = properties;
        this.clock = clock;
        this.limiter = new RateLimiter(properties.getRatePerSecond());
    }

    /**
     * Processes one batch and returns how many messages were claimed.
     */
    public void runOnce() {
        Instant now = clock.instant();
        if (inMaintenanceWindow(now)) {
            return;
        }
        List<Message> batch = outbox.claimDue(properties.getBatchSize(), now,
                now.plusMillis(properties.getLeaseMs()));
        if (batch.isEmpty()) {
            return;
        }
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Callable<Void>> tasks = new ArrayList<>();
            for (Message message : batch) {
                tasks.add(() -> {
                    process(message);
                    return null;
                });
            }
            pool.invokeAll(tasks);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private boolean inMaintenanceWindow(Instant now) {
        if (!properties.isMaintenanceWindowEnabled()) {
            return false;
        }
        LocalTime time = now.atZone(AppConfig.BUSINESS_ZONE).toLocalTime();
        return time.isBefore(MAINTENANCE_END);
    }

    private void process(Message message) {
        try {
            if (message.attempts() > 1 && reconcile(message)) {
                return;
            }
            limiter.acquire();
            String movementId = ledger.createMovement(message.reference(), message.creditNumber(),
                    message.amount(), message.concepts());
            outbox.markSent(message.id(), movementId, clock.instant());
        } catch (LedgerUnavailableException e) {
            retryLater(message, e.getMessage());
        } catch (LedgerRejectedException e) {
            log.error("Ledger permanently rejected reference={} reason={}", message.reference(), e.getMessage());
            outbox.markFailed(message.id(), e.getMessage());
        } catch (RuntimeException e) {
            log.error("Unexpected dispatch failure reference={} type={}", message.reference(),
                    e.getClass().getSimpleName());
            retryLater(message, e.getClass().getSimpleName());
        }
    }

    /** Returns true when LedgerCentral already holds the movement, so it must not be posted again. */
    private boolean reconcile(Message message) {
        limiter.acquire();
        List<String> existing = ledger.findMovementIds(message.reference());
        if (existing.isEmpty()) {
            return false;
        }
        if (existing.size() > 1) {
            log.error("Duplicate ledger movements already exist reference={} count={}", message.reference(),
                    existing.size());
        }
        outbox.markSent(message.id(), existing.get(0), clock.instant());
        log.info("Reconciled reference={} with existing ledger movement", message.reference());
        return true;
    }

    private void retryLater(Message message, String reason) {
        long backoff = Math.min(properties.getBaseBackoffMs() << Math.min(message.attempts() - 1, 20),
                properties.getMaxBackoffMs());
        long delay = ThreadLocalRandom.current().nextLong(backoff / 2, backoff + 1);
        outbox.reschedule(message.id(), clock.instant().plus(Duration.ofMillis(delay)), reason);
        log.warn("Ledger dispatch deferred reference={} attempt={} retryInMs={} reason={}", message.reference(),
                message.attempts(), delay, reason);
    }
}
