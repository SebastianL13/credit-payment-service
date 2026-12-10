package com.example.creditpayment.adapters.out.persistence;

import com.example.creditpayment.application.port.PaymentRepository;
import com.example.creditpayment.domain.model.Channel;
import com.example.creditpayment.domain.model.Payment;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaPaymentRepository extends JpaRepository<Payment, UUID>, PaymentRepository {

    @Override
    @EntityGraph(attributePaths = "applications")
    Optional<Payment> findByChannelAndChannelReference(Channel channel, String channelReference);

    @Override
    @EntityGraph(attributePaths = "applications")
    @Query("select p from Payment p where p.creditNumber = :number and p.createdAt >= :from and p.createdAt < :to "
            + "order by p.createdAt asc, p.id asc")
    List<Payment> findByCreditBetween(@Param("number") String creditNumber, @Param("from") Instant from,
                                      @Param("to") Instant to);
}
