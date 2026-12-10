package com.example.creditpayment.adapters.out.persistence;

import com.example.creditpayment.domain.model.PaymentApplication;
import com.example.creditpayment.domain.model.PaymentConcept;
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
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "payment_applications")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentApplicationJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id")
    private PaymentJpaEntity payment;

    @Enumerated(EnumType.STRING)
    @Column(name = "concept", nullable = false)
    private PaymentConcept concept;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    static PaymentApplicationJpaEntity fromDomain(PaymentApplication application, PaymentJpaEntity payment) {
        PaymentApplicationJpaEntity entity = new PaymentApplicationJpaEntity();
        entity.payment = payment;
        entity.concept = application.getConcept();
        entity.amount = application.getAmount();
        return entity;
    }

    PaymentApplication toDomain() {
        return new PaymentApplication(concept, amount);
    }
}
