package com.lol.beapi.lolbeapi.modules.game.web.request;

import jakarta.validation.constraints.NotBlank;

public record BanPickRequest(
        @NotBlank(message = "algorithmId는 필수입니다.")
        String algorithmId
) {
}
