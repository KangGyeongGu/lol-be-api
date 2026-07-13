package com.lol.beapi.lolbeapi.modules.game.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "game")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Game {

    @Id
    private UUID id;

    @Column(name = "room_id", nullable = false)
    private UUID roomId;

    @Enumerated(EnumType.STRING)
    @Column(name = "game_type", nullable = false)
    private GameType gameType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GameStage stage;

    @Column(name = "stage_started_at")
    private Instant stageStartedAt;

    @Column(name = "stage_deadline_at")
    private Instant stageDeadlineAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "final_banned_algorithm_id")
    private UUID finalBannedAlgorithmId;

    @Column(name = "final_picked_algorithm_id")
    private UUID finalPickedAlgorithmId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Builder(access = AccessLevel.PRIVATE)
    private Game(UUID id, UUID roomId, GameType gameType, GameStage stage,
                Instant stageStartedAt, Instant stageDeadlineAt, Instant startedAt, Instant finishedAt,
                UUID finalBannedAlgorithmId, UUID finalPickedAlgorithmId, Instant createdAt) {
        this.id = id;
        this.roomId = roomId;
        this.gameType = gameType;
        this.stage = stage;
        this.stageStartedAt = stageStartedAt;
        this.stageDeadlineAt = stageDeadlineAt;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.finalBannedAlgorithmId = finalBannedAlgorithmId;
        this.finalPickedAlgorithmId = finalPickedAlgorithmId;
        this.createdAt = createdAt;
    }

    public static Game of(UUID id, UUID roomId, GameType gameType, GameStage stage,
                 Instant stageStartedAt, Instant stageDeadlineAt, Instant startedAt, Instant finishedAt,
                 UUID finalBannedAlgorithmId, UUID finalPickedAlgorithmId, Instant createdAt) {
        return Game.builder()
                .id(id)
                .roomId(roomId)
                .gameType(gameType)
                .stage(stage)
                .stageStartedAt(stageStartedAt)
                .stageDeadlineAt(stageDeadlineAt)
                .startedAt(startedAt)
                .finishedAt(finishedAt)
                .finalBannedAlgorithmId(finalBannedAlgorithmId)
                .finalPickedAlgorithmId(finalPickedAlgorithmId)
                .createdAt(createdAt)
                .build();
    }

    public void enterPlay(Instant stageStartedAt, Instant stageDeadlineAt, UUID finalBannedAlgorithmId, UUID finalPickedAlgorithmId) {
        this.stage = GameStage.PLAY;
        this.stageStartedAt = stageStartedAt;
        this.stageDeadlineAt = stageDeadlineAt;
        this.finalBannedAlgorithmId = finalBannedAlgorithmId;
        this.finalPickedAlgorithmId = finalPickedAlgorithmId;
    }

    public void markFinished(Instant finishedAt) {
        this.stage = GameStage.FINISHED;
        this.finishedAt = finishedAt;
    }
}
