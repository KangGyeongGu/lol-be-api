package com.lol.beapi.lolbeapi.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "auth")
public record AuthProperties(
        long signupTokenExpiration,
        long refreshTokenExpiration
) {
}
