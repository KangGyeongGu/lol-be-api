package com.lol.beapi.lolbeapi.modules.room.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "room_kick")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RoomKick {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "room_id", nullable = false)
    private UUID roomId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "kicked_by_user_id", nullable = false)
    private UUID kickedByUserId;

    @Column(name = "kicked_at", nullable = false, updatable = false)
    private Instant kickedAt;

    @Builder(access = AccessLevel.PRIVATE)
    private RoomKick(UUID roomId, UUID userId, UUID kickedByUserId, Instant kickedAt) {
        this.roomId = roomId;
        this.userId = userId;
        this.kickedByUserId = kickedByUserId;
        this.kickedAt = kickedAt;
    }

    public static RoomKick of(UUID roomId, UUID userId, UUID kickedByUserId, Instant kickedAt) {
        return RoomKick.builder()
                .roomId(roomId)
                .userId(userId)
                .kickedByUserId(kickedByUserId)
                .kickedAt(kickedAt)
                .build();
    }
}
