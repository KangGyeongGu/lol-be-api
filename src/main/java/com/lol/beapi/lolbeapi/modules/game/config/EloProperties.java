package com.lol.beapi.lolbeapi.modules.game.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "game.elo")
public record EloProperties(
        int baseRating,
        int kPlacement,
        int kStable,
        int placementGameCount,
        int scoreDeltaMin,
        int scoreDeltaMax,
        double weightDelay,
        double weightRuntime,
        double weightMemory
) {
}
