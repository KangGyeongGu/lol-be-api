package com.lol.beapi.lolbeapi.state.game.dto;

import java.util.UUID;

public record GamePlayerState(
        UUID id,
        UUID playerId,
        UUID gameId,
        UUID userId,
        String connectionStatus,
        int scoreBefore,
        int coinBefore,
        Integer scoreAfter,
        Integer scoreDelta,
        String result
) {
}
