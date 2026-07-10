package com.lol.beapi.lolbeapi.modules.user.web.response;

import com.lol.beapi.lolbeapi.modules.user.domain.User;

public record UserSummaryResponse(
        String id,
        String nickname
) {
    public static UserSummaryResponse from(User user) {
        return new UserSummaryResponse(user.getId().toString(), user.getNickname());
    }
}
