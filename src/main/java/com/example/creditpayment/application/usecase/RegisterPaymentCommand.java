package com.example.creditpayment.application.usecase;

import com.example.creditpayment.domain.model.Channel;
import com.example.creditpayment.domain.model.ExtraPaymentType;
import java.math.BigDecimal;

public record RegisterPaymentCommand(String creditNumber, Channel channel, String channelReference,
                                     BigDecimal amount, String sourceAccount, ExtraPaymentType extraPaymentType) {

    /** Only the log-safe representation of the account is ever printed. */
    @Override
    public String toString() {
        return "RegisterPaymentCommand[credit=" + creditNumber + ", channel=" + channel + ", reference="
                + channelReference + ", amount=" + amount + "]";
    }
}
