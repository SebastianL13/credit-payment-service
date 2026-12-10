package com.example.creditpayment.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.ledger")
@Getter
@Setter
public class LedgerProperties {

    private String baseUrl = "http://localhost:8081";
    private String apiKey = "";
    private long connectTimeoutMs = 2000;
    private long requestTimeoutMs = 8000;
    private int ratePerSecond = 40;
    private int batchSize = 100;
    private long pollMs = 250;
    private long baseBackoffMs = 1000;
    private long maxBackoffMs = 300_000;
    private long leaseMs = 60_000;
    private boolean maintenanceWindowEnabled = true;
    private boolean dispatcherEnabled = true;

}
