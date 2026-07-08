package com.lol.beapi.lolbeapi.modules.game.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "game_pick", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"game_id", "user_id"})
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GamePick {

    @Id
    private UUID id;

    @Column(name = "game_id", nullable = false)
    private UUID gameId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "algorithm_id", nullable = false)
    private UUID algorithmId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Builder(access = AccessLevel.PRIVATE)
    private GamePick(UUID id, UUID gameId, UUID userId, UUID algorithmId, Instant createdAt) {
        this.id = id;
        this.gameId = gameId;
        this.userId = userId;
        this.algorithmId = algorithmId;
        this.createdAt = createdAt;
    }

    public static GamePick restore(UUID id, UUID gameId, UUID userId, UUID algorithmId, Instant createdAt) {
        return GamePick.builder()
                .id(id)
                .gameId(gameId)
                .userId(userId)
                .algorithmId(algorithmId)
                .createdAt(createdAt)
                .build();
    }
}
