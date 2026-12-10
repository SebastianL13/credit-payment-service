package com.example.creditpayment.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "payment_applications")
public class PaymentApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id")
    private Payment payment;

    @Enumerated(EnumType.STRING)
    @Column(name = "concept", nullable = false)
    private PaymentConcept concept;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    protected PaymentApplication() {
    }

    PaymentApplication(Payment payment, PaymentConcept concept, BigDecimal amount) {
        this.payment = payment;
        this.concept = concept;
        this.amount = amount;
    }

    public PaymentConcept getConcept() {
        return concept;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}
