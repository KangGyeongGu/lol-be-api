package com.lol.beapi.lolbeapi.modules.judge.client;

import com.lol.beapi.lolbeapi.modules.judge.domain.TestcaseResult;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record JudgeResultMessage(
        UUID gameId,
        UUID userId,
        String language,
        String sourceCode,
        Instant submittedAt,
        int submittedElapsedMs,
        String judgeStatus,
        int execTimeMs,
        int memoryKb,
        List<TestcaseResult> testcaseResults
) {
}
