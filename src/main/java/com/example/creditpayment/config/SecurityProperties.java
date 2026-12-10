package com.example.creditpayment.config;

import com.example.creditpayment.domain.model.Channel;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security")
public class SecurityProperties {

    private String encryptionKey = "";
    private Map<Channel, String> channelTokens = new EnumMap<>(Channel.class);

    public String getEncryptionKey() {
        return encryptionKey;
    }

    public void setEncryptionKey(String encryptionKey) {
        this.encryptionKey = encryptionKey;
    }

    public Map<Channel, String> getChannelTokens() {
        return channelTokens;
    }

    public void setChannelTokens(Map<Channel, String> channelTokens) {
        this.channelTokens = channelTokens;
    }
}
