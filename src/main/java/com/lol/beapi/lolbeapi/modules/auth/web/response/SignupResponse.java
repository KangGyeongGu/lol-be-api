package com.lol.beapi.lolbeapi.modules.auth.web.response;

import com.lol.beapi.lolbeapi.modules.user.web.response.UserSummaryResponse;

public record SignupResponse(
        String accessToken,
        String refreshToken,
        UserSummaryResponse user
) {
}
