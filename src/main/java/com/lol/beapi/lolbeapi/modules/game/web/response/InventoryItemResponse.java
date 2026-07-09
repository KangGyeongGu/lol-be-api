package com.lol.beapi.lolbeapi.modules.game.web.response;

public record InventoryItemResponse(
        String itemId,
        int remaining
) {
}
