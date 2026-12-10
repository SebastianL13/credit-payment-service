package com.example.creditpayment.application.usecase;

import com.example.creditpayment.domain.model.Credit;
import com.example.creditpayment.domain.model.Payment;
import org.springframework.stereotype.Component;

/** Placeholder replaced by the LedgerCentral outbox publisher. */
@Component
class NoOpPaymentRegisteredListener implements PaymentRegisteredListener {

    @Override
    public void onPaymentRegistered(Payment payment, Credit credit) {
        // intentionally empty
    }
}
