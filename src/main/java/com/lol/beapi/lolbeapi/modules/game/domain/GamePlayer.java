package com.lol.beapi.lolbeapi.modules.game.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "game_player", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"game_id", "user_id"})
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GamePlayer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "game_id", nullable = false)
    private UUID gameId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "player_id")
    private UUID playerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "connection_status", nullable = false)
    private ConnectionStatus connectionStatus = ConnectionStatus.CONNECTED;

    @Column(name = "score_before", nullable = false)
    private int scoreBefore;

    @Column(name = "coin_before")
    private Integer coinBefore;

    @Column(name = "score_after")
    private Integer scoreAfter;

    @Column(name = "score_delta")
    private Integer scoreDelta;

    @Column(name = "final_score_value")
    private Integer finalScoreValue;

    @Column(name = "rank_in_game")
    private Integer rankInGame;

    @Column
    private Boolean solved;

    @Enumerated(EnumType.STRING)
    @Column
    private GameResult result;

    @Column(name = "coin_delta")
    private Integer coinDelta;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    @Builder(access = AccessLevel.PRIVATE)
    private GamePlayer(UUID gameId, UUID userId, UUID playerId, int scoreBefore, Integer coinBefore) {
        this.gameId = gameId;
        this.userId = userId;
        this.playerId = playerId;
        this.scoreBefore = scoreBefore;
        this.coinBefore = coinBefore;
        this.joinedAt = Instant.now();
    }

    public static GamePlayer of(UUID gameId, UUID userId, UUID playerId, int scoreBefore, Integer coinBefore) {
        return GamePlayer.builder()
                .gameId(gameId)
                .userId(userId)
                .playerId(playerId)
                .scoreBefore(scoreBefore)
                .coinBefore(scoreBefore)
                .build();
    }

    public void applyResult(int scoreAfter, int scoreDelta, int finalScoreValue,
                            int rankInGame, boolean solved, GameResult result, int coinDelta) {
        this.scoreAfter = scoreAfter;
        this.scoreDelta = scoreDelta;
        this.finalScoreValue = finalScoreValue;
        this.rankInGame = rankInGame;
        this.solved = solved;
        this.result = result;
        this.coinDelta = coinDelta;
    }
}
