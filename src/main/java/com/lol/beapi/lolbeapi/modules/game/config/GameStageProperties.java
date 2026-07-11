package com.lol.beapi.lolbeapi.modules.game.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "game.stage-duration")
public record GameStageProperties(
        long ban,
        long pick,
        long shop,
        long play
) {
}
