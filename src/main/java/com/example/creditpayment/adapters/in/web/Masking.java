package com.example.creditpayment.adapters.in.web;

public final class Masking {

    private Masking() {
    }

    /** Keeps only the last four characters, e.g. {@code ******0022}. */
    public static String last4(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        if (value.length() <= 4) {
            return "*".repeat(value.length());
        }
        return "*".repeat(value.length() - 4) + value.substring(value.length() - 4);
    }
}
