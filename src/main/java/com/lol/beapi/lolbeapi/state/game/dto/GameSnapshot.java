package com.lol.beapi.lolbeapi.state.game.dto;

import java.util.List;

public record GameSnapshot(
        GameState game,
        List<GamePlayerState> players
) {
}
