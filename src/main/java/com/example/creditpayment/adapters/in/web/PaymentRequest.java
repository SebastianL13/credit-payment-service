package com.example.creditpayment.adapters.in.web;

import com.example.creditpayment.domain.model.Channel;
import com.example.creditpayment.domain.model.ExtraPaymentType;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record PaymentRequest(
        @JsonProperty("referencia_canal")
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9_-]{1,64}$", message = "invalid format")
        String channelReference,
        @JsonProperty("canal") @NotNull Channel channel,
        @JsonProperty("valor")
        @NotBlank @Pattern(regexp = "^(?!0+(\\.0{1,2})?$)\\d{1,15}(\\.\\d{1,2})?$",
                message = "must be a positive amount with at most two decimals")
        String amount,
        @JsonProperty("cuenta_origen")
        @NotBlank @Pattern(regexp = "^\\d{6,20}$", message = "must contain 6 to 20 digits")
        String sourceAccount,
        @JsonProperty("tipo_abono") ExtraPaymentType extraPaymentType) {

    /** Never print the account: this record can end up in logs through framework error messages. */
    @Override
    public String toString() {
        return "PaymentRequest[reference=" + channelReference + ", channel=" + channel + "]";
    }
}
