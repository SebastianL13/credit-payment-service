package com.example.creditpayment.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public class Payment {

    private final UUID id;

    private final String creditNumber;

    private final Channel channel;

    private final String channelReference;

    private final BigDecimal amount;

    private final String encryptedSourceAccount;

    private final String sourceAccountLast4;

    private final ExtraPaymentType extraPaymentType;

    private CreditStatus creditStatusAfter;

    private BigDecimal totalBalanceAfter;

    private BigDecimal dueAmountAfter;

    private final Instant createdAt;

    private List<PaymentApplication> applications = List.of();

    /** Records the allocation and the resulting credit snapshot so that retries can replay the original response. */
    public void recordOutcome(List<Allocation> allocations, Credit credit) {
        applications = allocations.stream().map(a -> new PaymentApplication(a.concept(), a.amount())).toList();
        this.creditStatusAfter = credit.getStatus();
        this.totalBalanceAfter = credit.totalBalance();
        this.dueAmountAfter = credit.dueAmount();
    }

    public static Payment restore(UUID id, String creditNumber, Channel channel, String channelReference,
                                  BigDecimal amount, String encryptedSourceAccount, String sourceAccountLast4,
                                  ExtraPaymentType extraPaymentType, Instant createdAt, CreditStatus creditStatusAfter,
                                  BigDecimal totalBalanceAfter, BigDecimal dueAmountAfter,
                                  List<PaymentApplication> applications) {
        Payment payment = new Payment(id, creditNumber, channel, channelReference, amount, encryptedSourceAccount,
                sourceAccountLast4, extraPaymentType, createdAt);
        payment.creditStatusAfter = creditStatusAfter;
        payment.totalBalanceAfter = totalBalanceAfter;
        payment.dueAmountAfter = dueAmountAfter;
        payment.applications = List.copyOf(applications);
        return payment;
    }
}
