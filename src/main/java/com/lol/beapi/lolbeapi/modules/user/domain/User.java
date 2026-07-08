package com.lol.beapi.lolbeapi.modules.user.domain;

import com.lol.beapi.lolbeapi.common.domain.BaseTimeEntity;
import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "kakao_id", nullable = false, unique = true, length = 255)
    private String kakaoId;

    @Column(nullable = false, unique = true, length = 20)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Language language;

    @Column(nullable = false)
    private int score;

    @Column(nullable = false)
    private int coin = 3000;

    @Column(name = "active_game_id")
    private UUID activeGameId;

    public static User create(String kakaoId, String nickname, Language language) {
        User user = new User();
        user.kakaoId = kakaoId;
        user.nickname = nickname;
        user.language = language;
        return user;
    }

    public void addCoin(int delta) {
        if (this.coin + delta < 0) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_COIN);
        }
        this.coin += delta;
    }

    public void addScore(int delta) {
        this.score = Math.max(0, this.score + delta);
    }

    public void enterGame(UUID gameId) {
        this.activeGameId = gameId;
    }

    public void leaveGame() {
        this.activeGameId = null;
    }
}
