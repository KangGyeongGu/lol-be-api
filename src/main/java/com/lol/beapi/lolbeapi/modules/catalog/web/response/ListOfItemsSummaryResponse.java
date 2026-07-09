package com.lol.beapi.lolbeapi.modules.catalog.web.response;

import java.util.List;

public record ListOfItemsSummaryResponse(
        List<ItemSummaryResponse> items
) {
}
