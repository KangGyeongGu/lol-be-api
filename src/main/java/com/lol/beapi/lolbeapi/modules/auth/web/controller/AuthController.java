package com.lol.beapi.lolbeapi.modules.auth.web.controller;

import com.lol.beapi.lolbeapi.common.dto.ApiResponse;
import com.lol.beapi.lolbeapi.common.util.RequestContextHolder;
import com.lol.beapi.lolbeapi.common.util.SecurityUtil;
import com.lol.beapi.lolbeapi.modules.auth.service.AuthService;
import com.lol.beapi.lolbeapi.modules.auth.web.request.KakaoLoginRequest;
import com.lol.beapi.lolbeapi.modules.auth.web.request.ReissueRequest;
import com.lol.beapi.lolbeapi.modules.auth.web.request.SignupRequest;
import com.lol.beapi.lolbeapi.modules.auth.web.response.LoginResponse;
import com.lol.beapi.lolbeapi.modules.auth.web.response.ReissueResponse;
import com.lol.beapi.lolbeapi.modules.auth.web.response.SignupResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/kakao/login")
    public ApiResponse<LoginResponse> kakaoLogin(@Valid @RequestBody KakaoLoginRequest request) {
        LoginResponse response = authService.kakaoLogin(request);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

    @PostMapping("/signup")
    public ApiResponse<SignupResponse> signup(@Valid @RequestBody SignupRequest request) {
        SignupResponse response = authService.signup(request);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

    @PostMapping("/reissue")
    public ApiResponse<ReissueResponse> reissue(@Valid @RequestBody ReissueRequest request) {
        ReissueResponse response = authService.reissue(request);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        String userId = SecurityUtil.getCurrentUserId();
        authService.logout(userId);
        return ApiResponse.success(null, RequestContextHolder.getRequestId());
    }
}
