package com.lol.beapi.lolbeapi.modules.judge.web.response;

import java.time.Instant;

public record SubmitAcceptedResponse(
        boolean accepted,
        Instant submittedAt,
        long submittedElapsedMs
) {
}
