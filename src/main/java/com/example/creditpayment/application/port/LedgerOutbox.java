package com.example.creditpayment.application.port;

import com.example.creditpayment.domain.model.Allocation;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface LedgerOutbox {

    record Message(UUID id, UUID paymentId, String reference, String creditNumber, BigDecimal amount,
                   List<Allocation> concepts, int attempts) {
    }

    /** Must run inside the payment transaction. */
    void enqueue(UUID paymentId, String reference, String creditNumber, BigDecimal amount,
                 List<Allocation> concepts, Instant now);

    /**
     * Atomically leases due messages (PENDING, or SENDING whose lease expired) and increments their attempts.
     * Uses row locks with SKIP LOCKED so several instances never take the same message.
     */
    List<Message> claimDue(int limit, Instant now, Instant leaseUntil);

    void markSent(UUID id, String movementId, Instant now);

    void reschedule(UUID id, Instant nextAttemptAt, String error);

    void markFailed(UUID id, String error);

    Map<String, Long> countByStatus();
}
