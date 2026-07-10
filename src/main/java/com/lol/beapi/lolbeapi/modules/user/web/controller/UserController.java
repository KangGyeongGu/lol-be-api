package com.lol.beapi.lolbeapi.modules.user.web.controller;

import com.lol.beapi.lolbeapi.common.dto.ApiResponse;
import com.lol.beapi.lolbeapi.common.util.RequestContextHolder;
import com.lol.beapi.lolbeapi.common.util.SecurityUtil;
import com.lol.beapi.lolbeapi.modules.user.service.UserService;
import com.lol.beapi.lolbeapi.modules.user.web.response.UserProfileResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public ApiResponse<UserProfileResponse> getMyProfile() {
        String userId = SecurityUtil.getCurrentUserId();
        UserProfileResponse response = userService.getMyProfile(userId);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }
}
