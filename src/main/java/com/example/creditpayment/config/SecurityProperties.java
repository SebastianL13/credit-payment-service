package com.example.creditpayment.config;

import com.example.creditpayment.domain.model.Channel;
import java.util.EnumMap;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security")
@Getter
@Setter
public class SecurityProperties {

    private String encryptionKey = "";
    private Map<Channel, String> channelTokens = new EnumMap<>(Channel.class);

}
