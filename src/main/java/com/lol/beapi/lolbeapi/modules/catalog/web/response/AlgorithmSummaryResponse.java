package com.lol.beapi.lolbeapi.modules.catalog.web.response;

import com.lol.beapi.lolbeapi.modules.catalog.domain.Algorithm;

public record AlgorithmSummaryResponse(
        String algorithmId,
        String name
) {
    public static AlgorithmSummaryResponse from(Algorithm algorithm) {
        return new AlgorithmSummaryResponse(
                algorithm.getId().toString(),
                algorithm.getName()
        );
    }
}
