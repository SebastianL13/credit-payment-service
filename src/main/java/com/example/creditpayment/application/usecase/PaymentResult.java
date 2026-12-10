package com.example.creditpayment.application.usecase;

import com.example.creditpayment.domain.model.Payment;

public record PaymentResult(Payment payment, boolean replayed) {
}
