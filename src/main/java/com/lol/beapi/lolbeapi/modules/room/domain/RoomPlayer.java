package com.lol.beapi.lolbeapi.modules.room.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "room_player")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RoomPlayer {

    @Id
    private UUID id;

    @Column(name = "room_id", nullable = false)
    private UUID roomId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "participant_status", nullable = false)
    private ParticipantStatus participantStatus;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    @Column(name = "left_at")
    private Instant leftAt;

    @Column(name = "disconnected_at")
    private Instant disconnectedAt;

    @Builder(access = AccessLevel.PRIVATE)
    private RoomPlayer(UUID id, UUID roomId, UUID userId, ParticipantStatus participantStatus, Instant joinedAt, Instant leftAt, Instant disconnectedAt) {
        this.id = id;
        this.roomId = roomId;
        this.userId = userId;
        this.participantStatus = participantStatus;
        this.joinedAt = joinedAt;
        this.leftAt = leftAt;
        this.disconnectedAt = disconnectedAt;
    }

    public static RoomPlayer of(UUID id, UUID roomId, UUID userId, ParticipantStatus participantStatus, Instant joinedAt, Instant leftAt, Instant disconnectedAt) {
        return RoomPlayer.builder()
                .id(id)
                .roomId(roomId)
                .userId(userId)
                .participantStatus(participantStatus)
                .joinedAt(joinedAt)
                .leftAt(leftAt)
                .disconnectedAt(disconnectedAt)
                .build();
    }
}
