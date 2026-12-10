package com.example.creditpayment.application.usecase;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.ledger.dispatcher-enabled", havingValue = "true", matchIfMissing = true)
class LedgerDispatchScheduler {

    private final LedgerDispatcher dispatcher;

    LedgerDispatchScheduler(LedgerDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @Scheduled(fixedDelayString = "${app.ledger.poll-ms:250}")
    void dispatch() {
        dispatcher.runOnce();
    }
}
