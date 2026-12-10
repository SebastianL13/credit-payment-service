package com.example.creditpayment.adapters.out.persistence;

import com.example.creditpayment.domain.model.Channel;
import com.example.creditpayment.domain.model.CreditStatus;
import com.example.creditpayment.domain.model.ExtraPaymentType;
import com.example.creditpayment.domain.model.Payment;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "payments")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentJpaEntity {

    @Id
    private UUID id;

    @Column(name = "credit_number", nullable = false)
    private String creditNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false)
    private Channel channel;

    @Column(name = "channel_reference", nullable = false)
    private String channelReference;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "source_account_encrypted", nullable = false)
    private String encryptedSourceAccount;

    @Column(name = "source_account_last4", nullable = false)
    private String sourceAccountLast4;

    @Enumerated(EnumType.STRING)
    @Column(name = "extra_payment_type")
    private ExtraPaymentType extraPaymentType;

    @Enumerated(EnumType.STRING)
    @Column(name = "credit_status", nullable = false)
    private CreditStatus creditStatusAfter;

    @Column(name = "total_balance", nullable = false)
    private BigDecimal totalBalanceAfter;

    @Column(name = "due_amount", nullable = false)
    private BigDecimal dueAmountAfter;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL)
    @OrderBy("id ASC")
    private List<PaymentApplicationJpaEntity> applications = new ArrayList<>();

    static PaymentJpaEntity fromDomain(Payment payment) {
        PaymentJpaEntity entity = new PaymentJpaEntity();
        entity.id = payment.getId();
        entity.creditNumber = payment.getCreditNumber();
        entity.channel = payment.getChannel();
        entity.channelReference = payment.getChannelReference();
        entity.amount = payment.getAmount();
        entity.encryptedSourceAccount = payment.getEncryptedSourceAccount();
        entity.sourceAccountLast4 = payment.getSourceAccountLast4();
        entity.extraPaymentType = payment.getExtraPaymentType();
        entity.creditStatusAfter = payment.getCreditStatusAfter();
        entity.totalBalanceAfter = payment.getTotalBalanceAfter();
        entity.dueAmountAfter = payment.getDueAmountAfter();
        entity.createdAt = payment.getCreatedAt();
        payment.getApplications().forEach(application ->
                entity.applications.add(PaymentApplicationJpaEntity.fromDomain(application, entity)));
        return entity;
    }

    Payment toDomain() {
        return Payment.restore(id, creditNumber, channel, channelReference, amount, encryptedSourceAccount,
                sourceAccountLast4, extraPaymentType, createdAt, creditStatusAfter, totalBalanceAfter, dueAmountAfter,
                applications.stream().map(PaymentApplicationJpaEntity::toDomain).toList());
    }
}
