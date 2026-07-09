package com.lol.beapi.lolbeapi.modules.judge.web.request;

import com.lol.beapi.lolbeapi.modules.user.domain.Language;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SubmitRequest(
        @NotNull Language language,
        @NotBlank String sourceCode
) {
}
