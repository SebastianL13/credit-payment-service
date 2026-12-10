package com.example.creditpayment.domain.model;

import java.math.BigDecimal;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public class PaymentApplication {

    private final PaymentConcept concept;
    private final BigDecimal amount;
}
