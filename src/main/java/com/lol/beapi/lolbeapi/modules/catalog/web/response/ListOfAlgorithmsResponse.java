package com.lol.beapi.lolbeapi.modules.catalog.web.response;

import java.util.List;

public record ListOfAlgorithmsResponse(
        List<AlgorithmSummaryResponse> algorithms
) {
}
