package com.example.creditpayment.adapters.in.web;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ErrorResponse(@JsonProperty("codigo") String code, @JsonProperty("mensaje") String message) {
}
