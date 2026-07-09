package com.lol.beapi.lolbeapi.modules.auth.web.request;

import com.lol.beapi.lolbeapi.modules.user.domain.Language;
import com.lol.beapi.lolbeapi.modules.user.domain.User;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SignupRequest(
        @NotBlank String signupToken,
        @NotBlank @Size(min=1, max=20) String nickname,
        @NotNull Language language
        ) {
    public User toEntity(String kakaoId) {
        return User.create(kakaoId, nickname, language());
    }
}
