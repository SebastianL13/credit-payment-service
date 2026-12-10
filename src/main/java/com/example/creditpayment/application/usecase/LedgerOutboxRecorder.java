package com.example.creditpayment.application.usecase;

import com.example.creditpayment.application.port.LedgerOutbox;
import com.example.creditpayment.domain.model.Credit;
import com.example.creditpayment.domain.model.Payment;
import java.time.Clock;
import org.springframework.stereotype.Component;

/** Enqueues the ledger event inside the payment transaction: either both are committed or neither is. */
@Component
class LedgerOutboxRecorder implements PaymentRegisteredListener {

    private final LedgerOutbox outbox;
    private final Clock clock;

    LedgerOutboxRecorder(LedgerOutbox outbox, Clock clock) {
        this.outbox = outbox;
        this.clock = clock;
    }

    @Override
    public void onPaymentRegistered(Payment payment, Credit credit) {
        var concepts = payment.getApplications().stream()
                .map(a -> new com.example.creditpayment.domain.model.Allocation(a.getConcept(), a.getAmount()))
                .toList();
        outbox.enqueue(payment.getId(), payment.getChannelReference(), payment.getCreditNumber(),
                payment.getAmount(), concepts, clock.instant());
    }
}
