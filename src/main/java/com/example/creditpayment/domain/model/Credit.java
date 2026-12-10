package com.example.creditpayment.domain.model;

import com.example.creditpayment.domain.exception.BusinessRuleException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "credits")
public class Credit {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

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

    protected Credit() {
    }

    public Credit(String creditNumber, String customerDocument, CreditStatus status, BigDecimal principalBalance,
                  BigDecimal pendingInstallmentPrincipal, BigDecimal pendingCurrentInterest,
                  BigDecimal pendingLateInterest, BigDecimal pendingInsurance, BigDecimal monthlyInstallment,
                  int remainingMonths) {
        this.creditNumber = creditNumber;
        this.customerDocument = customerDocument;
        this.status = status;
        this.principalBalance = principalBalance;
        this.pendingInstallmentPrincipal = pendingInstallmentPrincipal;
        this.pendingCurrentInterest = pendingCurrentInterest;
        this.pendingLateInterest = pendingLateInterest;
        this.pendingInsurance = pendingInsurance;
        this.monthlyInstallment = monthlyInstallment;
        this.remainingMonths = remainingMonths;
    }

    /** Insurance + late interest + current interest + pending installment principal. */
    public BigDecimal dueAmount() {
        return pendingInsurance.add(pendingLateInterest).add(pendingCurrentInterest)
                .add(pendingInstallmentPrincipal);
    }

    /** Principal balance + current interest + late interest + insurance. */
    public BigDecimal totalBalance() {
        return principalBalance.add(pendingCurrentInterest).add(pendingLateInterest).add(pendingInsurance);
    }

    /**
     * Applies a payment following article 14: insurance, late interest, current interest, installment principal
     * and, for any excess over the due amount, extraordinary principal payment.
     */
    public List<Allocation> applyPayment(BigDecimal amount) {
        if (status == CreditStatus.CANCELADO) {
            throw new BusinessRuleException("CREDITO_CANCELADO", "The credit is cancelled and does not accept payments");
        }
        if (amount.signum() <= 0) {
            throw new BusinessRuleException("VALOR_INVALIDO", "The payment amount must be positive");
        }
        if (amount.compareTo(totalBalance()) > 0) {
            throw new BusinessRuleException("PAGO_SUPERIOR_AL_SALDO_TOTAL",
                    "The payment exceeds the total balance of the credit");
        }

        List<Allocation> allocations = new ArrayList<>();
        BigDecimal remaining = amount;

        BigDecimal insurance = remaining.min(pendingInsurance);
        remaining = register(allocations, PaymentConcept.SEGURO, insurance, remaining);
        pendingInsurance = pendingInsurance.subtract(insurance);

        BigDecimal late = remaining.min(pendingLateInterest);
        remaining = register(allocations, PaymentConcept.MORA, late, remaining);
        pendingLateInterest = pendingLateInterest.subtract(late);

        BigDecimal current = remaining.min(pendingCurrentInterest);
        remaining = register(allocations, PaymentConcept.INTERES_CORRIENTE, current, remaining);
        pendingCurrentInterest = pendingCurrentInterest.subtract(current);

        BigDecimal installment = remaining.min(pendingInstallmentPrincipal);
        remaining = register(allocations, PaymentConcept.CAPITAL_CUOTA, installment, remaining);
        pendingInstallmentPrincipal = pendingInstallmentPrincipal.subtract(installment);
        principalBalance = principalBalance.subtract(installment);

        // The total-balance check guarantees the excess never exceeds the remaining principal.
        register(allocations, PaymentConcept.ABONO_CAPITAL, remaining, remaining);
        principalBalance = principalBalance.subtract(remaining);

        updateStatus();
        return allocations;
    }

    private static BigDecimal register(List<Allocation> allocations, PaymentConcept concept, BigDecimal applied,
                                       BigDecimal remaining) {
        if (applied.signum() > 0) {
            allocations.add(new Allocation(concept, applied));
        }
        return remaining.subtract(applied);
    }

    private void updateStatus() {
        if (totalBalance().signum() == 0) {
            status = CreditStatus.CANCELADO;
            remainingMonths = 0;
            monthlyInstallment = ZERO;
        } else if (status == CreditStatus.EN_MORA && pendingLateInterest.signum() == 0
                && pendingInstallmentPrincipal.signum() == 0) {
            status = CreditStatus.VIGENTE;
        }
    }

    public String getCreditNumber() {
        return creditNumber;
    }

    public String getCustomerDocument() {
        return customerDocument;
    }

    public CreditStatus getStatus() {
        return status;
    }

    public BigDecimal getPrincipalBalance() {
        return principalBalance;
    }

    public BigDecimal getPendingInstallmentPrincipal() {
        return pendingInstallmentPrincipal;
    }

    public BigDecimal getPendingCurrentInterest() {
        return pendingCurrentInterest;
    }

    public BigDecimal getPendingLateInterest() {
        return pendingLateInterest;
    }

    public BigDecimal getPendingInsurance() {
        return pendingInsurance;
    }

    public BigDecimal getMonthlyInstallment() {
        return monthlyInstallment;
    }

    public int getRemainingMonths() {
        return remainingMonths;
    }
}
