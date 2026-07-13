package com.lol.beapi.lolbeapi.modules.judge.client;

import java.time.Instant;
import java.util.UUID;

public record JudgeRequestMessage(
        UUID gameId,
        UUID userId,
        UUID algorithmId,
        String language,
        String sourceCode,
        int timeLimitMs,
        int memoryLimitKb,
        Instant submittedAt,
        int submittedElapsedMs
) {
}
