package com.example.creditpayment.adapters.out.persistence;

import com.example.creditpayment.application.port.CreditRepository;
import com.example.creditpayment.domain.model.Credit;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaCreditRepository extends JpaRepository<Credit, String>, CreditRepository {

    @Override
    @Query("select c from Credit c where c.creditNumber = :number")
    Optional<Credit> findByCreditNumber(@Param("number") String number);

    @Override
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Credit c where c.creditNumber = :number")
    Optional<Credit> findByCreditNumberForUpdate(@Param("number") String number);
}
