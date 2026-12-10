package com.example.creditpayment.adapters.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.creditpayment.application.port.CreditRepository;
import com.example.creditpayment.application.port.PaymentRepository;
import com.example.creditpayment.domain.model.Channel;
import com.example.creditpayment.domain.model.Credit;
import com.example.creditpayment.domain.model.ExtraPaymentType;
import com.example.creditpayment.domain.model.Payment;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:adapter-test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL")
@ActiveProfiles("test")
class PersistenceAdapterIntegrationTest {

    @Autowired
    CreditRepository credits;
    @Autowired
    PaymentRepository payments;
    @Autowired
    PlatformTransactionManager transactionManager;
    @Autowired
    EntityManagerFactory entityManagerFactory;

    @Test
    void onlyPersistenceClassesAreJpaEntities() {
        assertThat(entityManagerFactory.getMetamodel().getEntities())
                .extracting(entity -> entity.getJavaType().getPackageName())
                .containsOnly("com.example.creditpayment.adapters.out.persistence");
    }

    @Test
    void returnsFullyLoadedDomainObjectsAfterTransactionEnds() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        Payment saved = transaction.execute(status -> {
            Credit credit = credits.findByCreditNumberForUpdate("LI-000150").orElseThrow();
            Payment payment = payment(credit, "PERSIST-1");
            credits.save(credit);
            payments.save(payment);
            return payment;
        });

        Payment loaded = payments.findByChannelAndChannelReference(Channel.APP, "PERSIST-1").orElseThrow();
        List<Payment> history = payments.findByCreditBetween("LI-000150", Instant.EPOCH,
                Instant.parse("2100-01-01T00:00:00Z"));

        assertThat(loaded).usingRecursiveComparison().isEqualTo(saved);
        assertThat(history).hasSize(1);
        assertThat(history.getFirst()).usingRecursiveComparison().isEqualTo(saved);
        assertThat(credits.findByCreditNumber("LI-000150").orElseThrow().totalBalance())
                .isEqualByComparingTo(saved.getTotalBalanceAfter());
    }

    private Payment payment(Credit credit, String reference) {
        BigDecimal amount = new BigDecimal("200000.00");
        Payment payment = new Payment(UUID.randomUUID(), credit.getCreditNumber(), Channel.APP, reference, amount,
                "encrypted-account", "9031", ExtraPaymentType.REDUCIR_CUOTA, Instant.parse("2026-10-30T16:00:00Z"));
        payment.recordOutcome(credit.applyPayment(amount), credit);
        return payment;
    }
}
