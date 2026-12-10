package com.example.creditpayment.application.usecase;

import com.example.creditpayment.domain.model.Credit;
import com.example.creditpayment.domain.model.Payment;

/** Invoked inside the payment transaction; used to enqueue the LedgerCentral outbox event atomically. */
public interface PaymentRegisteredListener {

    void onPaymentRegistered(Payment payment, Credit credit);
}
