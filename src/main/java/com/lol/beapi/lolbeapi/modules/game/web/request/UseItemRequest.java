package com.lol.beapi.lolbeapi.modules.game.web.request;

import jakarta.validation.constraints.NotBlank;

public record UseItemRequest(
        @NotBlank String itemId,
        @NotBlank String targetPlayerId
) {
}
