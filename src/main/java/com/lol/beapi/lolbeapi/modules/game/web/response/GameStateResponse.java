package com.lol.beapi.lolbeapi.modules.game.web.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.lol.beapi.lolbeapi.modules.game.domain.GameStage;
import com.lol.beapi.lolbeapi.modules.game.domain.GameType;
import com.lol.beapi.lolbeapi.state.game.dto.GamePlayerState;
import com.lol.beapi.lolbeapi.state.game.dto.GameState;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GameStateResponse(
        String gameId,
        String roomId,
        GameType gameType,
        GameStage stage,
        long remainingMs,
        String finalBannedAlgorithmId,
        String finalPickedAlgorithmId,
        List<GamePlayerResponse> players,
        int coin,
        InventoryResponse inventory
) {
    public static GameStateResponse of(GameState game, List<GamePlayerState> players, long coin, InventoryResponse inventory) {
        List<GamePlayerResponse> playerResponses = players.stream()
                .map(GamePlayerResponse::from)
                .toList();

        return new GameStateResponse(
                game.id().toString(),
                game.roomId().toString(),
                GameType.valueOf(game.gameType()),
                GameStage.valueOf(game.stage()),
                game.calculateRemainingMs(),
                game.finalBannedAlgorithmId() != null
                        ? game.finalBannedAlgorithmId().toString() : null,
                game.finalPickedAlgorithmId() != null
                        ? game.finalPickedAlgorithmId().toString() : null,
                playerResponses,
                (int) coin,
                inventory
        );
    }
}
