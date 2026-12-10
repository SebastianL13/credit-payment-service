package com.example.creditpayment.adapters.out.persistence;

import com.example.creditpayment.domain.model.Credit;
import com.example.creditpayment.domain.model.CreditStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "credits")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class CreditJpaEntity {

    @Id
    @Column(name = "credit_number")
    private String creditNumber;

    @Column(name = "customer_document", nullable = false)
    private String customerDocument;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private CreditStatus status;

    @Column(name = "principal_balance", nullable = false)
    private BigDecimal principalBalance;

    @Column(name = "pending_installment_principal", nullable = false)
    private BigDecimal pendingInstallmentPrincipal;

    @Column(name = "pending_current_interest", nullable = false)
    private BigDecimal pendingCurrentInterest;

    @Column(name = "pending_late_interest", nullable = false)
    private BigDecimal pendingLateInterest;

    @Column(name = "pending_insurance", nullable = false)
    private BigDecimal pendingInsurance;

    @Column(name = "monthly_installment", nullable = false)
    private BigDecimal monthlyInstallment;

    @Column(name = "remaining_months", nullable = false)
    private int remainingMonths;

    static CreditJpaEntity fromDomain(Credit credit) {
        return new CreditJpaEntity(credit.getCreditNumber(), credit.getCustomerDocument(), credit.getStatus(),
                credit.getPrincipalBalance(), credit.getPendingInstallmentPrincipal(),
                credit.getPendingCurrentInterest(), credit.getPendingLateInterest(), credit.getPendingInsurance(),
                credit.getMonthlyInstallment(), credit.getRemainingMonths());
    }

    Credit toDomain() {
        return new Credit(creditNumber, customerDocument, status, principalBalance, pendingInstallmentPrincipal,
                pendingCurrentInterest, pendingLateInterest, pendingInsurance, monthlyInstallment, remainingMonths);
    }
}
