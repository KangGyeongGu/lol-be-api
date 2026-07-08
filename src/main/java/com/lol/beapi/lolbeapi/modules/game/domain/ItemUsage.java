package com.lol.beapi.lolbeapi.modules.game.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "item_usage")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ItemUsage {

    @Id
    private UUID id;

    @Column(name = "game_id", nullable = false)
    private UUID gameId;

    @Column(name = "from_user_id", nullable = false)
    private UUID fromUserId;

    @Column(name = "to_user_id", nullable = false)
    private UUID toUserId;

    @Column(name = "item_id", nullable = false)
    private UUID itemId;

    @Column(name = "used_at", nullable = false, updatable = false)
    private Instant usedAt;

    @Builder(access = AccessLevel.PRIVATE)
    private ItemUsage(UUID id, UUID gameId, UUID fromUserId, UUID toUserId, UUID itemId, Instant usedAt) {
        this.id = id;
        this.gameId = gameId;
        this.fromUserId = fromUserId;
        this.toUserId = toUserId;
        this.itemId = itemId;
        this.usedAt = usedAt;
    }

    public static ItemUsage of(UUID id, UUID gameId, UUID fromUserId, UUID toUserId, UUID itemId, Instant usedAt) {
        return ItemUsage.builder()
                .id(id)
                .gameId(gameId)
                .fromUserId(fromUserId)
                .toUserId(toUserId)
                .itemId(itemId)
                .usedAt(usedAt)
                .build();
    }
}
