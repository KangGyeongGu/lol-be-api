package com.lol.beapi.lolbeapi.modules.game.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "game")
public record GameProperties(
        ShopConfig shop,
        ResultConfig result
) {
    public record ShopConfig(
            int maxItemTypes,
            int maxSpellTypes,
            int maxItemQuantity,
            int maxSpellQuantity
    ) {
    }

    public record ResultConfig(
            int solvedBaseCoin
    ) {
    }
}
