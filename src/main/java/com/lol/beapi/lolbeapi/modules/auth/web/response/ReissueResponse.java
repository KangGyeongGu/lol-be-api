package com.lol.beapi.lolbeapi.modules.auth.web.response;

public record ReissueResponse(
        String accessToken,
        String refreshToken
) {
}
