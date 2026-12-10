package com.example.creditpayment.domain.model;

import java.math.BigDecimal;

public record Allocation(PaymentConcept concept, BigDecimal amount) {
}
