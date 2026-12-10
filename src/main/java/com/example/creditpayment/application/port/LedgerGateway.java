package com.example.creditpayment.application.port;

import com.example.creditpayment.domain.model.Allocation;
import java.math.BigDecimal;
import java.util.List;

/** Port to LedgerCentral. The provider offers no idempotency key, so callers must reconcile before re-posting. */
public interface LedgerGateway {

    /** Creates a NEW movement on every call. */
    String createMovement(String reference, String creditNumber, BigDecimal amount, List<Allocation> concepts);

    /** Ids of the movements already registered for the reference. */
    List<String> findMovementIds(String reference);

    /** Timeout, I/O failure, 429 or 5xx: the outcome may be unknown, retry after reconciling. */
    class LedgerUnavailableException extends RuntimeException {
        public LedgerUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** Non-retryable rejection (4xx other than 429). */
    class LedgerRejectedException extends RuntimeException {
        public LedgerRejectedException(String message) {
            super(message);
        }
    }
}
