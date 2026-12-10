package com.example.creditpayment.adapters.in.web;

import com.example.creditpayment.config.SecurityProperties;
import com.example.creditpayment.domain.model.Channel;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Authenticates each channel with its own bearer token and exposes the channel as a request attribute. */
@Component
public class ChannelAuthenticationFilter extends OncePerRequestFilter {

    public static final String CHANNEL_ATTRIBUTE = "authenticatedChannel";
    private static final String BEARER = "Bearer ";

    private final Map<Channel, byte[]> tokens = new java.util.EnumMap<>(Channel.class);
    private final ObjectMapper objectMapper;

    public ChannelAuthenticationFilter(SecurityProperties properties, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        properties.getChannelTokens().forEach((channel, token) -> {
            if (token != null && !token.isBlank()) {
                tokens.put(channel, token.getBytes(StandardCharsets.UTF_8));
            }
        });
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<Channel> channel = authenticate(request.getHeader(HttpHeaders.AUTHORIZATION));
        if (channel.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getOutputStream(),
                    new ErrorResponse("NO_AUTENTICADO", "Missing or invalid credentials"));
            return;
        }
        request.setAttribute(CHANNEL_ATTRIBUTE, channel.get());
        chain.doFilter(request, response);
    }

    private Optional<Channel> authenticate(String header) {
        if (header == null || !header.startsWith(BEARER)) {
            return Optional.empty();
        }
        byte[] presented = header.substring(BEARER.length()).trim().getBytes(StandardCharsets.UTF_8);
        Channel match = null;
        // Compare against every channel (no early exit) so timing does not reveal which token matched.
        for (Map.Entry<Channel, byte[]> entry : tokens.entrySet()) {
            if (MessageDigest.isEqual(entry.getValue(), presented)) {
                match = entry.getKey();
            }
        }
        return Optional.ofNullable(match);
    }
}
