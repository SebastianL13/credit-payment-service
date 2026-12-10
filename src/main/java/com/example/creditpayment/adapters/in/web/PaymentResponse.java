package com.example.creditpayment.adapters.in.web;

import com.example.creditpayment.domain.model.Payment;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;

public record PaymentResponse(
        @JsonProperty("id_pago") String paymentId,
        @JsonProperty("referencia_canal") String channelReference,
        @JsonProperty("canal") String channel,
        @JsonProperty("valor") String amount,
        @JsonProperty("fecha") Instant date,
        @JsonProperty("estado_pago") String paymentStatus,
        @JsonProperty("aplicacion") List<ApplicationItem> applications,
        @JsonProperty("credito") CreditSummary credit) {

    public record ApplicationItem(
            @JsonProperty("concepto") String concept,
            @JsonProperty("valor") String amount) {
    }

    public record CreditSummary(
            @JsonProperty("estado") String status,
            @JsonProperty("saldo_total") String totalBalance,
            @JsonProperty("valor_exigible") String dueAmount) {
    }

    public static PaymentResponse from(Payment payment) {
        List<ApplicationItem> items = payment.getApplications().stream()
                .map(a -> new ApplicationItem(a.getConcept().name(), CreditResponse.money(a.getAmount())))
                .toList();
        return new PaymentResponse(payment.getId().toString(), payment.getChannelReference(),
                payment.getChannel().name(), CreditResponse.money(payment.getAmount()), payment.getCreatedAt(),
                "APLICADO", items,
                new CreditSummary(payment.getCreditStatusAfter().name(),
                        CreditResponse.money(payment.getTotalBalanceAfter()),
                        CreditResponse.money(payment.getDueAmountAfter())));
    }
}
