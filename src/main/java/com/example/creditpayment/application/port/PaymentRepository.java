package com.example.creditpayment.application.port;

import com.example.creditpayment.domain.model.Channel;
import com.example.creditpayment.domain.model.Payment;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository {

    Optional<Payment> findByChannelAndChannelReference(Channel channel, String channelReference);

    /** Payments of a credit created in {@code [from, to)}, oldest first, with their applications loaded. */
    List<Payment> findByCreditBetween(String creditNumber, Instant from, Instant to);

    Payment save(Payment payment);
}
