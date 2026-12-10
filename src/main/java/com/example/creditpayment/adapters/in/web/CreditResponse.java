package com.example.creditpayment.adapters.in.web;

import com.example.creditpayment.domain.model.Credit;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.math.RoundingMode;

public record CreditResponse(
        @JsonProperty("numero_credito") String creditNumber,
        @JsonProperty("documento_cliente") String customerDocument,
        @JsonProperty("estado") String status,
        @JsonProperty("saldo_capital") String principalBalance,
        @JsonProperty("capital_cuota_pendiente") String pendingInstallmentPrincipal,
        @JsonProperty("interes_corriente_pendiente") String pendingCurrentInterest,
        @JsonProperty("interes_mora_pendiente") String pendingLateInterest,
        @JsonProperty("seguro_pendiente") String pendingInsurance,
        @JsonProperty("valor_exigible") String dueAmount,
        @JsonProperty("saldo_total") String totalBalance,
        @JsonProperty("cuota_mensual") String monthlyInstallment,
        @JsonProperty("plazo_restante_meses") int remainingMonths) {

    static String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
    }

    public static CreditResponse from(Credit credit) {
        return new CreditResponse(credit.getCreditNumber(), Masking.last4(credit.getCustomerDocument()),
                credit.getStatus().name(), money(credit.getPrincipalBalance()),
                money(credit.getPendingInstallmentPrincipal()), money(credit.getPendingCurrentInterest()),
                money(credit.getPendingLateInterest()), money(credit.getPendingInsurance()),
                money(credit.dueAmount()), money(credit.totalBalance()), money(credit.getMonthlyInstallment()),
                credit.getRemainingMonths());
    }
}
