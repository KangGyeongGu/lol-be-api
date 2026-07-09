package com.lol.beapi.lolbeapi.modules.user.web.response;

import com.lol.beapi.lolbeapi.modules.user.domain.User;

public record UserProfileResponse(
        String userId,
        String nickname,
        String language,
        int score,
        int coin,
        String activeGameId
) {
    public static UserProfileResponse from(User user) {
        return new UserProfileResponse(
                user.getId().toString(),
                user.getNickname(),
                user.getLanguage().name(),
                user.getScore(),
                user.getCoin(),
                user.getActiveGameId() != null ? user.getActiveGameId().toString() : null
        );
    }
}
