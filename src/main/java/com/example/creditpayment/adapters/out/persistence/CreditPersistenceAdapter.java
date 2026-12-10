package com.example.creditpayment.adapters.out.persistence;

import com.example.creditpayment.application.port.CreditRepository;
import com.example.creditpayment.domain.model.Credit;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CreditPersistenceAdapter implements CreditRepository {

    private final JpaCreditRepository repository;

    @Override
    public Optional<Credit> findByCreditNumber(String creditNumber) {
        return repository.findById(creditNumber).map(CreditJpaEntity::toDomain);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Credit> findByCreditNumberForUpdate(String creditNumber) {
        return repository.findByCreditNumberForUpdate(creditNumber).map(CreditJpaEntity::toDomain);
    }

    @Override
    @Transactional
    public Credit save(Credit credit) {
        return repository.save(CreditJpaEntity.fromDomain(credit)).toDomain();
    }
}
