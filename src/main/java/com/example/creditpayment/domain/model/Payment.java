package com.example.creditpayment.domain.model;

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

@Entity
@Table(name = "pagos")
public class Payment {

    @Id
    private UUID id;

    @Column(name = "numero_credito", nullable = false)
    private String creditNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "canal", nullable = false)
    private Channel channel;

    @Column(name = "referencia_canal", nullable = false)
    private String channelReference;

    @Column(name = "valor", nullable = false)
    private BigDecimal amount;

    @Column(name = "cuenta_origen_cifrada", nullable = false)
    private String encryptedSourceAccount;

    @Column(name = "cuenta_origen_ultimos4", nullable = false)
    private String sourceAccountLast4;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_abono")
    private ExtraPaymentType extraPaymentType;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_credito", nullable = false)
    private CreditStatus creditStatusAfter;

    @Column(name = "saldo_total", nullable = false)
    private BigDecimal totalBalanceAfter;

    @Column(name = "valor_exigible", nullable = false)
    private BigDecimal dueAmountAfter;

    @Column(name = "creado_en", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL)
    @OrderBy("id ASC")
    private List<PaymentApplication> applications = new ArrayList<>();

    protected Payment() {
    }

    public Payment(UUID id, String creditNumber, Channel channel, String channelReference, BigDecimal amount,
                   String encryptedSourceAccount, String sourceAccountLast4, ExtraPaymentType extraPaymentType,
                   Instant createdAt) {
        this.id = id;
        this.creditNumber = creditNumber;
        this.channel = channel;
        this.channelReference = channelReference;
        this.amount = amount;
        this.encryptedSourceAccount = encryptedSourceAccount;
        this.sourceAccountLast4 = sourceAccountLast4;
        this.extraPaymentType = extraPaymentType;
        this.createdAt = createdAt;
    }

    /** Records the allocation and the resulting credit snapshot so that retries can replay the original response. */
    public void recordOutcome(List<Allocation> allocations, Credit credit) {
        allocations.forEach(a -> applications.add(new PaymentApplication(this, a.concept(), a.amount())));
        this.creditStatusAfter = credit.getStatus();
        this.totalBalanceAfter = credit.totalBalance();
        this.dueAmountAfter = credit.dueAmount();
    }

    public UUID getId() {
        return id;
    }

    public String getCreditNumber() {
        return creditNumber;
    }

    public Channel getChannel() {
        return channel;
    }

    public String getChannelReference() {
        return channelReference;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getSourceAccountLast4() {
        return sourceAccountLast4;
    }

    public ExtraPaymentType getExtraPaymentType() {
        return extraPaymentType;
    }

    public CreditStatus getCreditStatusAfter() {
        return creditStatusAfter;
    }

    public BigDecimal getTotalBalanceAfter() {
        return totalBalanceAfter;
    }

    public BigDecimal getDueAmountAfter() {
        return dueAmountAfter;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<PaymentApplication> getApplications() {
        return applications;
    }
}
