package com.example.creditpayment.application.port;

public interface SensitiveDataCipher {

    String encrypt(String plainText);

    String decrypt(String cipherText);
}
