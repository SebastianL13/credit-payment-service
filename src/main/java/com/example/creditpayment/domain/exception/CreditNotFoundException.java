package com.example.creditpayment.domain.exception;

public class CreditNotFoundException extends RuntimeException {

    public CreditNotFoundException(String creditNumber) {
        super("Credit not found: " + creditNumber);
    }
}
