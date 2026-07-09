package com.lol.beapi.lolbeapi.modules.judge.web.response;

import com.lol.beapi.lolbeapi.modules.judge.domain.Submission;

public record JudgeResultPayload(
        String submissionId,
        String gameId,
        String judgeStatus,
        int execTimeMs,
        int memoryKb,
        int submittedElapsedMs,
        boolean solved
) {
    public static JudgeResultPayload from(Submission submission, String gameId) {
        return new JudgeResultPayload(
                submission.getId().toString(),
                gameId,
                submission.getJudgeStatus().name(),
                submission.getExecTimeMs(),
                submission.getMemoryKb(),
                submission.getSubmittedElapsedMs(),
                submission.isSolved()
        );
    }
}
