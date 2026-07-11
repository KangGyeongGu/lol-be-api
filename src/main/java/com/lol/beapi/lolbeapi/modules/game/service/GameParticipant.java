package com.lol.beapi.lolbeapi.modules.game.service;

import java.util.UUID;

public record GameParticipant(
        UUID playerId,
        UUID userId
) {
}
