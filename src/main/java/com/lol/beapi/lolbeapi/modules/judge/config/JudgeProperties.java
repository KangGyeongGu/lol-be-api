package com.lol.beapi.lolbeapi.modules.judge.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "judge")
public record JudgeProperties(
        String callbackSecret
) {
}
