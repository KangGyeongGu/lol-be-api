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
@Table(name = "spell_usage")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SpellUsage {

    @Id
    private UUID id;

    @Column(name = "game_id", nullable = false)
    private UUID gameId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "spell_id", nullable = false)
    private UUID spellId;

    @Column(name = "used_at", nullable = false, updatable = false)
    private Instant usedAt;

    @Builder(access = AccessLevel.PRIVATE)
    private SpellUsage(UUID id, UUID gameId, UUID userId, UUID spellId, Instant usedAt) {
        this.id = id;
        this.gameId = gameId;
        this.userId = userId;
        this.spellId = spellId;
        this.usedAt = usedAt;
    }

    public static SpellUsage of(UUID id, UUID gameId, UUID userId, UUID spellId, Instant usedAt) {
        return SpellUsage.builder()
                .id(id)
                .gameId(gameId)
                .userId(userId)
                .spellId(spellId)
                .usedAt(usedAt)
                .build();
    }
}
