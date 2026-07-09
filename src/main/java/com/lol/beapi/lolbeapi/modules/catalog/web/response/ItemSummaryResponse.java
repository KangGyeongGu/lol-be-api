package com.lol.beapi.lolbeapi.modules.catalog.web.response;

import com.lol.beapi.lolbeapi.modules.catalog.domain.Item;

public record ItemSummaryResponse(
        String itemId,
        String name,
        String iconKey,
        String description,
        int durationSec,
        int price
) {
    public static ItemSummaryResponse from(Item item) {
        return new ItemSummaryResponse(
                item.getId().toString(),
                item.getName(),
                item.getIconKey(),
                item.getDescription(),
                item.getDurationSec(),
                item.getPrice()
        );
    }
}
