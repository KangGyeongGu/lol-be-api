package com.lol.beapi.lolbeapi.modules.auth.web.request;

import jakarta.validation.constraints.NotBlank;

public record KakaoLoginRequest(
        @NotBlank String authorizationCode
) {
}
