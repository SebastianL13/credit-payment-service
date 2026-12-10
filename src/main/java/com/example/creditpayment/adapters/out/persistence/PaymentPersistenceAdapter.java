package com.example.creditpayment.adapters.out.persistence;

import com.example.creditpayment.application.port.PaymentRepository;
import com.example.creditpayment.domain.model.Channel;
import com.example.creditpayment.domain.model.Payment;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentPersistenceAdapter implements PaymentRepository {

    private final JpaPaymentRepository repository;

    @Override
    public Optional<Payment> findByChannelAndChannelReference(Channel channel, String channelReference) {
        return repository.findByChannelAndChannelReference(channel, channelReference).map(PaymentJpaEntity::toDomain);
    }

    @Override
    public List<Payment> findByCreditBetween(String creditNumber, Instant from, Instant to) {
        return repository.findByCreditBetween(creditNumber, from, to).stream().map(PaymentJpaEntity::toDomain).toList();
    }

    @Override
    @Transactional
    public Payment save(Payment payment) {
        // Flush before the JDBC outbox insert checks its payment foreign key, without committing the transaction.
        return repository.saveAndFlush(PaymentJpaEntity.fromDomain(payment)).toDomain();
    }
}
