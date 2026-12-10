package com.example.creditpayment.adapters.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.creditpayment.domain.model.Channel;
import com.example.creditpayment.domain.model.Credit;
import com.example.creditpayment.domain.model.CreditStatus;
import com.example.creditpayment.domain.model.ExtraPaymentType;
import com.example.creditpayment.domain.model.Payment;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PersistenceMappingTest {

    private Credit credit() {
        return new Credit("LI-000143", "71705855", CreditStatus.EN_MORA, new BigDecimal("10800000.00"),
                new BigDecimal("696800.00"), new BigDecimal("341281.78"), new BigDecimal("80880.52"),
                new BigDecimal("28080.00"), new BigDecimal("533080.89"), 31);
    }

    @Test
    void creditRoundTripPreservesEveryFieldWithoutSharingMutableState() {
        Credit original = credit();
        CreditJpaEntity entity = CreditJpaEntity.fromDomain(original);
        Credit restored = entity.toDomain();

        assertThat(restored).usingRecursiveComparison().isEqualTo(original);
        restored.applyPayment(new BigDecimal("10.00"));
        assertThat(entity.toDomain()).usingRecursiveComparison().isEqualTo(original);
    }

    @Test
    void paymentRoundTripPreservesHistoricalSnapshotAndApplicationOrder() {
        Credit credit = credit();
        BigDecimal amount = credit.dueAmount().add(new BigDecimal("100.00"));
        Payment payment = new Payment(UUID.randomUUID(), credit.getCreditNumber(), Channel.APP, "MAPPING-1",
                amount, "encrypted-account", "9031", ExtraPaymentType.REDUCIR_PLAZO,
                Instant.parse("2026-10-30T16:00:00Z"));
        payment.recordOutcome(credit.applyPayment(amount), credit);
        PaymentJpaEntity entity = PaymentJpaEntity.fromDomain(payment);

        // Later credit changes must not alter the historical response of a replayed payment.
        credit.applyPayment(credit.totalBalance());
        Payment restored = entity.toDomain();

        assertThat(restored).usingRecursiveComparison().isEqualTo(payment);
        assertThat(restored.getCreditStatusAfter()).isEqualTo(CreditStatus.VIGENTE);
        assertThat(restored.getApplications()).hasSize(5);
        assertThatThrownBy(() -> restored.getApplications().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
