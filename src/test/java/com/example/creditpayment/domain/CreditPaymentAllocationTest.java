package com.example.creditpayment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.creditpayment.domain.exception.BusinessRuleException;
import com.example.creditpayment.domain.model.Allocation;
import com.example.creditpayment.domain.model.Credit;
import com.example.creditpayment.domain.model.CreditStatus;
import com.example.creditpayment.domain.model.PaymentConcept;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class CreditPaymentAllocationTest {

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    /** LI-000143 from the seed data. */
    private static Credit lateCredit() {
        return new Credit("LI-000143", "71705855", CreditStatus.EN_MORA, d("10800000.00"), d("696800.00"),
                d("341281.78"), d("80880.52"), d("28080.00"), d("533080.89"), 31);
    }

    /** LI-000150 from the seed data. */
    private static Credit currentCredit() {
        return new Credit("LI-000150", "1036518856", CreditStatus.VIGENTE, d("8900000.00"), d("890000.00"),
                d("140620.67"), d("0.00"), d("11570.00"), d("1042190.67"), 10);
    }

    private static Credit cancelledCredit() {
        return new Credit("LI-000108", "1017225639", CreditStatus.CANCELADO, d("0.00"), d("0.00"), d("0.00"),
                d("0.00"), d("0.00"), d("0.00"), 0);
    }

    @Test
    void computesDueAmountAndTotalBalanceFromGlossary() {
        Credit credit = lateCredit();

        assertThat(credit.dueAmount()).isEqualByComparingTo("1147042.30");
        assertThat(credit.totalBalance()).isEqualByComparingTo("11250242.30");
    }

    @Test
    void paymentIsAllocatedInRegulatoryOrder() {
        Credit credit = lateCredit();

        List<Allocation> allocations = credit.applyPayment(d("1147042.30"));

        assertThat(allocations).extracting(Allocation::concept).containsExactly(PaymentConcept.SEGURO,
                PaymentConcept.MORA, PaymentConcept.INTERES_CORRIENTE, PaymentConcept.CAPITAL_CUOTA);
        assertThat(allocations).extracting(Allocation::amount).usingComparatorForType(BigDecimal::compareTo,
                BigDecimal.class).containsExactly(d("28080.00"), d("80880.52"), d("341281.78"), d("696800.00"));
        assertThat(credit.dueAmount()).isEqualByComparingTo("0.00");
        assertThat(credit.getPrincipalBalance()).isEqualByComparingTo("10103200.00");
    }

    @Test
    void partialPaymentCoveringOnlyInsuranceAndPartOfLateInterest() {
        Credit credit = lateCredit();

        List<Allocation> allocations = credit.applyPayment(d("50000.00"));

        assertThat(allocations).hasSize(2);
        assertThat(allocations.get(0)).isEqualTo(new Allocation(PaymentConcept.SEGURO, d("28080.00")));
        assertThat(allocations.get(1).concept()).isEqualTo(PaymentConcept.MORA);
        assertThat(allocations.get(1).amount()).isEqualByComparingTo("21920.00");
        assertThat(credit.getPendingLateInterest()).isEqualByComparingTo("58960.52");
        assertThat(credit.getStatus()).isEqualTo(CreditStatus.EN_MORA);
    }

    @Test
    void partialPaymentIntoInstallmentPrincipalReducesPrincipalBalance() {
        Credit credit = currentCredit();

        credit.applyPayment(d("200000.00"));

        assertThat(credit.getPendingInstallmentPrincipal()).isEqualByComparingTo(        "842190.67");
                assertThat(credit.getPrincipalBalance()).isEqualByComparingTo("8852190.67");
        assertThat(credit.getStatus()).isEqualTo(CreditStatus.VIGENTE);
    }

    @Test
    void excessOverDueAmountIsExtraordinaryPrincipalPayment() {
        Credit credit = currentCredit();
        BigDecimal due = credit.dueAmount();

        List<Allocation> allocations = credit.applyPayment(due.add(d("1000000.00")));

        Allocation last = allocations.get(allocations.size() - 1);
        assertThat(last.concept()).isEqualTo(PaymentConcept.ABONO_CAPITAL);
        assertThat(last.amount()).isEqualByComparingTo("1000000.00");
        assertThat(credit.getPrincipalBalance()).isEqualByComparingTo("7010000.00");
        assertThat(credit.dueAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    void lateCreditBecomesCurrentWhenLateInterestAndInstallmentPrincipalAreZero() {
        Credit credit = lateCredit();

        credit.applyPayment(credit.dueAmount());

        assertThat(credit.getStatus()).isEqualTo(CreditStatus.VIGENTE);
    }

    @Test
    void lateCreditStaysLateWhenInstallmentPrincipalRemains() {
        Credit credit = lateCredit();

        credit.applyPayment(credit.dueAmount().subtract(d("0.01")));

        assertThat(credit.getStatus()).isEqualTo(CreditStatus.EN_MORA);
        assertThat(credit.getPendingInstallmentPrincipal()).isEqualByComparingTo("0.01");
    }

    @Test
    void payingExactTotalBalanceCancelsTheCredit() {
        Credit credit = currentCredit();

        credit.applyPayment(credit.totalBalance());

        assertThat(credit.getStatus()).isEqualTo(CreditStatus.CANCELADO);
        assertThat(credit.totalBalance()).isEqualByComparingTo("0.00");
        assertThat(credit.getRemainingMonths()).isZero();
    }

    @Test
    void paymentAboveTotalBalanceIsRejectedWithoutChangingTheCredit() {
        Credit credit = currentCredit();
        BigDecimal before = credit.totalBalance();

        assertThatThrownBy(() -> credit.applyPayment(before.add(d("0.01"))))
                .isInstanceOfSatisfying(BusinessRuleException.class,
                        e -> assertThat(e.code()).isEqualTo("PAGO_SUPERIOR_AL_SALDO_TOTAL"));
        assertThat(credit.totalBalance()).isEqualByComparingTo(before);
    }

    @Test
    void cancelledCreditDoesNotAcceptPayments() {
        Credit credit = cancelledCredit();

        assertThatThrownBy(() -> credit.applyPayment(d("1.00")))
                .isInstanceOfSatisfying(BusinessRuleException.class,
                        e -> assertThat(e.code()).isEqualTo("CREDITO_CANCELADO"));
    }

    @Test
    void zeroOrNegativePaymentIsRejected() {
        Credit credit = currentCredit();

        assertThatThrownBy(() -> credit.applyPayment(d("0.00"))).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> credit.applyPayment(d("-5.00"))).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void installmentPrincipalIsPaidFromDueAmountNotFromMonthlyInstallment() {
        // LI-000129: monthly installment (7.77M) is lower than its pending installment principal (14.32M).
        Credit credit = new Credit("LI-000129", "1020682211", CreditStatus.EN_MORA, d("35800000.00"),
                d("14320000.00"), d("1131280.24"), d("87016.38"), d("93080.00"), d("7772180.12"), 5);

        assertThat(credit.dueAmount()).isEqualByComparingTo("15631376.62");
        credit.applyPayment(credit.dueAmount());
        assertThat(credit.getStatus()).isEqualTo(CreditStatus.VIGENTE);
        assertThat(credit.getPrincipalBalance()).isEqualByComparingTo("21480000.00");
    }

    @Test
    void allocationsAlwaysSumToThePaymentAmount() {
        Credit credit = lateCredit();
        BigDecimal amount = d("2500000.37");

        BigDecimal total = credit.applyPayment(amount).stream().map(Allocation::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertThat(total).isEqualByComparingTo(amount);
    }
}
