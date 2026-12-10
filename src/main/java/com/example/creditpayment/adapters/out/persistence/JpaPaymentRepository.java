package com.example.creditpayment.adapters.out.persistence;

import com.example.creditpayment.domain.model.Channel;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaPaymentRepository extends JpaRepository<PaymentJpaEntity, UUID> {

    @EntityGraph(attributePaths = "applications")
    Optional<PaymentJpaEntity> findByChannelAndChannelReference(Channel channel, String channelReference);

    @EntityGraph(attributePaths = "applications")
    @Query("select p from PaymentJpaEntity p where p.creditNumber = :number and p.createdAt >= :from and p.createdAt < :to "
            + "order by p.createdAt asc, p.id asc")
    List<PaymentJpaEntity> findByCreditBetween(@Param("number") String creditNumber, @Param("from") Instant from,
                                               @Param("to") Instant to);
}
