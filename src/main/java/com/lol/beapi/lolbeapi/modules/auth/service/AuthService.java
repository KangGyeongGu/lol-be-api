package com.lol.beapi.lolbeapi.modules.auth.service;

import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import com.lol.beapi.lolbeapi.common.security.AuthTokenProvider;
import com.lol.beapi.lolbeapi.modules.auth.web.request.KakaoLoginRequest;
import com.lol.beapi.lolbeapi.modules.auth.web.request.ReissueRequest;
import com.lol.beapi.lolbeapi.modules.auth.web.request.SignupRequest;
import com.lol.beapi.lolbeapi.modules.auth.web.response.LoginResponse;
import com.lol.beapi.lolbeapi.modules.auth.web.response.ReissueResponse;
import com.lol.beapi.lolbeapi.modules.auth.web.response.SignupResponse;
import com.lol.beapi.lolbeapi.modules.user.domain.User;
import com.lol.beapi.lolbeapi.modules.user.repository.UserRepository;
import com.lol.beapi.lolbeapi.modules.user.web.response.UserSummaryResponse;
import com.lol.beapi.lolbeapi.state.auth.dto.RefreshTokenState;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final KakaoApiClient kakaoApiClient;
    private final AuthTokenProvider authTokenProvider;
    private final UserRepository userRepository;

    @Transactional
    public LoginResponse kakaoLogin(KakaoLoginRequest request) {
        String kakaoAccessToken = kakaoApiClient.getAccessToken(request.authorizationCode());
        String kakaoId = kakaoApiClient.getUserKakaoId(kakaoAccessToken);
        Optional<User> existingUser = userRepository.findByKakaoId(kakaoId);

        if (existingUser.isPresent()) {
            User user = existingUser.get();
            String accessToken = authTokenProvider.createAccessToken(user.getId());
            String refreshToken = authTokenProvider.createRefreshToken(user.getId());
            return LoginResponse.ok(accessToken, refreshToken, UserSummaryResponse.from(user));
        }

        String signupToken = authTokenProvider.createSignupToken(kakaoId);
        return LoginResponse.signupRequired(signupToken);
    }

    @Transactional
    public SignupResponse signup(SignupRequest request) {
        String kakaoId = authTokenProvider.parseSignupToken(request.signupToken());

        if (userRepository.findByKakaoId(kakaoId).isPresent()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "이미 가입된 사용자입니다.");
        }

        if (userRepository.existsByNickname(request.nickname())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "이미 사용 중인 닉네임입니다.");
        }

        try {
            User user = request.toEntity(kakaoId);
            userRepository.save(user);

            String accessToken = authTokenProvider.createAccessToken(user.getId());
            String refreshToken = authTokenProvider.createRefreshToken(user.getId());

            return new SignupResponse(accessToken, refreshToken, UserSummaryResponse.from(user));
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "이미 가입된 사용자입니다.");
        }
    }

    @Transactional
    public void logout(String userId) {
        authTokenProvider.revokeRefreshToken(UUID.fromString(userId));
    }

    @Transactional
    public ReissueResponse reissue(ReissueRequest request) {
        RefreshTokenState refreshTokenEntry = authTokenProvider.findRefreshToken(request.refreshToken());

        if (refreshTokenEntry.isExpired()) {
            authTokenProvider.discardRefreshToken(refreshTokenEntry);
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "만료된 refresh Token입니다. 다시 로그인해주세요.");
        }

        if (!authTokenProvider.discardRefreshToken(refreshTokenEntry)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "이미 사용된 Refresh Token입니다. 다시 로그인해주세요.");
        }

        String newAccessToken = authTokenProvider.createAccessToken(refreshTokenEntry.userId());
        String newRefreshToken = authTokenProvider.createRefreshToken(refreshTokenEntry.userId());

        return new ReissueResponse(newAccessToken, newRefreshToken);
    }
}
