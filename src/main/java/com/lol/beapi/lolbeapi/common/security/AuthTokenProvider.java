package com.lol.beapi.lolbeapi.common.security;

import com.lol.beapi.lolbeapi.common.config.AuthProperties;
import com.lol.beapi.lolbeapi.common.config.JwtProperties;
import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import com.lol.beapi.lolbeapi.state.auth.dto.RefreshTokenState;
import com.lol.beapi.lolbeapi.state.auth.store.RefreshTokenStore;
import com.lol.beapi.lolbeapi.state.auth.store.SignupTokenStore;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Slf4j
@Component
public class AuthTokenProvider {

    private final JwtTokenProvider jwtTokenProvider;
    private final AuthProperties authProperties;
    private final SignupTokenStore signupTokenStore;
    private final RefreshTokenStore refreshTokenStore;
    private final SecretKey secretKey;

    public AuthTokenProvider(
            JwtTokenProvider jwtTokenProvider,
            JwtProperties jwtProperties,
            AuthProperties authProperties,
            SignupTokenStore signupTokenStore,
            RefreshTokenStore refreshTokenStore
    ) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.authProperties = authProperties;
        this.signupTokenStore = signupTokenStore;
        this.refreshTokenStore = refreshTokenStore;
        this.secretKey = Keys.hmacShaKeyFor(jwtProperties.secretKey().getBytes(StandardCharsets.UTF_8));
    }

    public String createAccessToken(UUID userId) {
        return jwtTokenProvider.createToken(userId.toString());
    }

    public String createSignupToken(String kakaoId) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + authProperties.signupTokenExpiration());
        String jwtId = UUID.randomUUID().toString();

        return Jwts.builder()
                .subject(kakaoId)
                .claim("type", "signup")
                .id(jwtId)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(secretKey, Jwts.SIG.HS256)
                .compact();
    }

    public String parseSignupToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String type = claims.get("type", String.class);
            if (!"signup".equals(type)) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED, "유효하지 않은 가입 토큰입니다.");
            }

            String jwtId = claims.getId();
            if (jwtId == null) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED, "유효하지 않은 가입 토큰입니다.");
            }

            signupTokenStore.markAsUsed(jwtId, claims.getExpiration().toInstant());

            return claims.getSubject();
        } catch (BusinessException ex) {
            throw ex;
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "유효하지 않은 가입 토큰입니다.");
        }
    }

    public String createRefreshToken(UUID userId) {
        String rawToken = UUID.randomUUID().toString();
        String tokenHash = DigestUtils.sha256Hex(rawToken);

        Instant expiresAt = Instant.now().plusMillis(authProperties.refreshTokenExpiration());
        refreshTokenStore.save(userId, tokenHash, expiresAt);

        return rawToken;
    }

    public void revokeRefreshToken(UUID userId) {
        refreshTokenStore.deleteAllByUserId(userId);
    }

    public RefreshTokenState findRefreshToken(String rawToken) {
        String tokenHash = DigestUtils.sha256Hex(rawToken);

        return refreshTokenStore.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "유효하지 않은 Refresh Token입니다."));
    }

    public boolean discardRefreshToken(RefreshTokenState entry) {
        return refreshTokenStore.delete(entry);
    }
}
