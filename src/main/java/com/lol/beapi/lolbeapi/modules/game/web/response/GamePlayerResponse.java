package com.lol.beapi.lolbeapi.modules.game.web.response;

import com.lol.beapi.lolbeapi.state.game.dto.GamePlayerState;

public record GamePlayerResponse(
        String playerId,
        String connectionStatus,
        int scoreBefore,
        Integer scoreAfter,
        Integer scoreDelta,
        String result
) {
    public static GamePlayerResponse from(GamePlayerState player) {
        return new GamePlayerResponse(
                player.playerId().toString(),
                player.connectionStatus(),
                player.scoreBefore(),
                player.scoreAfter(),
                player.scoreDelta(),
                player.result()
        );
    }
}
