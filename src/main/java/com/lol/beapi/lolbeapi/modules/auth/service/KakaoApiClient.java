package com.lol.beapi.lolbeapi.modules.auth.service;

import com.lol.beapi.lolbeapi.common.config.KakaoProperties;
import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import com.lol.beapi.lolbeapi.modules.auth.web.response.KakaoTokenResponse;
import com.lol.beapi.lolbeapi.modules.auth.web.response.KakaoUserInfoResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

import java.util.function.Supplier;

@Slf4j
@Component
public class KakaoApiClient {

    private final KakaoProperties kakaoProperties;
    private final RestClient restClient;

    public KakaoApiClient(KakaoProperties kakaoProperties, RestClient.Builder restClientBuilder) {
        this.kakaoProperties = kakaoProperties;
        this.restClient = restClientBuilder.build();
    }

    public String getAccessToken(String authorizationCode) {
        return execute(() -> {
            MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
            params.add("grant_type", "authorization_code");
            params.add("client_id", kakaoProperties.clientId());
            params.add("redirect_uri", kakaoProperties.redirectUri());
            params.add("code", authorizationCode);
            params.add("client_secret", kakaoProperties.clientSecret());

            KakaoTokenResponse response = restClient.post()
                    .uri(kakaoProperties.tokenUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(params)
                    .retrieve()
                    .body(KakaoTokenResponse.class);

            if (response == null || response.accessToken() == null) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED, "카카오 인증에 실패했습니다.");
            }

            return response.accessToken();
        });
    }

    public String getUserKakaoId(String kakaoAccessToken) {
        return execute(() -> {
            KakaoUserInfoResponse response = restClient.post()
                    .uri(kakaoProperties.userInfoUri())
                    .header("Authorization", "Bearer " + kakaoAccessToken)
                    .retrieve()
                    .body(KakaoUserInfoResponse.class);

            if (response == null || response.id() == null) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED, "카카오 인증에 실패했습니다.");
            }

            return response.id().toString();
        });
    }

    private <T> T execute(Supplier<T> request) {
        try {
            return request.get();
        } catch (BusinessException ex) {
            throw ex;
        } catch (HttpClientErrorException ex) {
            log.warn("Kakao API 클라이언트 오류: status={}, body={}", ex.getStatusCode(), ex.getResponseBodyAsString());
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "카카오 인증에 실패했습니다.");
        } catch (HttpServerErrorException ex) {
            log.error("Kakao API 서버 오류: status={}", ex.getStatusCode());
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        } catch (Exception ex) {
            log.error("Kakao API 호출 중 예상치 못한 오류 발생", ex);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }
}
