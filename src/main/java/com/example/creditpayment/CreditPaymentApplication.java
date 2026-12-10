package com.example.creditpayment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CreditPaymentApplication {

    public static void main(String[] args) {
        SpringApplication.run(CreditPaymentApplication.class, args);
    }
}
