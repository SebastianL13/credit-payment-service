package com.example.creditpayment.adapters.out.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaCreditRepository extends JpaRepository<CreditJpaEntity, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CreditJpaEntity c where c.creditNumber = :number")
    Optional<CreditJpaEntity> findByCreditNumberForUpdate(@Param("number") String number);
}
