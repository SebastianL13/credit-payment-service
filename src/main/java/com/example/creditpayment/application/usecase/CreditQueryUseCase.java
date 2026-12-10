package com.example.creditpayment.application.usecase;

import com.example.creditpayment.application.port.CreditRepository;
import com.example.creditpayment.application.port.PaymentRepository;
import com.example.creditpayment.domain.exception.CreditNotFoundException;
import com.example.creditpayment.domain.model.Credit;
import com.example.creditpayment.domain.model.Payment;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CreditQueryUseCase {

    private final CreditRepository credits;
    private final PaymentRepository payments;

    public CreditQueryUseCase(CreditRepository credits, PaymentRepository payments) {
        this.credits = credits;
        this.payments = payments;
    }

    @Transactional(readOnly = true)
    public Credit getCredit(String creditNumber) {
        return credits.findByCreditNumber(creditNumber).orElseThrow(() -> new CreditNotFoundException(creditNumber));
    }

    @Transactional(readOnly = true)
    public List<Payment> listPayments(String creditNumber, Instant from, Instant to) {
        credits.findByCreditNumber(creditNumber).orElseThrow(() -> new CreditNotFoundException(creditNumber));
        return payments.findByCreditBetween(creditNumber, from, to);
    }
}
