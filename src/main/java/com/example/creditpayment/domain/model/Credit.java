package com.example.creditpayment.domain.model;

import com.example.creditpayment.domain.exception.BusinessRuleException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class Credit {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private String creditNumber;

    private String customerDocument;

    private CreditStatus status;

    private BigDecimal principalBalance;

    private BigDecimal pendingInstallmentPrincipal;

    private BigDecimal pendingCurrentInterest;

    private BigDecimal pendingLateInterest;

    private BigDecimal pendingInsurance;

    private BigDecimal monthlyInstallment;

    private int remainingMonths;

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

}
