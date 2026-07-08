package com.lol.beapi.lolbeapi.modules.room.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "room_host_history")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RoomHostHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "room_id", nullable = false)
    private UUID roomId;

    @Column(name = "from_user_id")
    private UUID fromUserId;

    @Column(name = "to_user_id")
    private UUID toUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HostChangeReason reason;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    @Builder(access = AccessLevel.PRIVATE)
    private RoomHostHistory(UUID roomId, UUID fromUserId, UUID toUserId, HostChangeReason reason, Instant changedAt) {
        this.roomId = roomId;
        this.fromUserId = fromUserId;
        this.toUserId = toUserId;
        this.reason = reason;
        this.changedAt = changedAt;
    }

    public static RoomHostHistory of(UUID roomId, UUID fromUserId, UUID toUserId, HostChangeReason reason, Instant changedAt) {
        return RoomHostHistory.builder()
                .roomId(roomId)
                .fromUserId(fromUserId)
                .toUserId(toUserId)
                .reason(reason)
                .changedAt(changedAt)
                .build();
    }
}
