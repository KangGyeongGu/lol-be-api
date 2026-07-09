package com.lol.beapi.lolbeapi.modules.game.web.response;

import java.util.List;

public record InventoryResponse(
        List<InventoryItemResponse> items,
        List<InventorySpellResponse> spells
) {
    public static InventoryResponse empty() {
        return new InventoryResponse(List.of(), List.of());
    }
}
