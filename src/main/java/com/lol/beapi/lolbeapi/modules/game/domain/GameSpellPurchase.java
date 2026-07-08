package com.lol.beapi.lolbeapi.modules.game.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "game_spell_purchase")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GameSpellPurchase {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "game_id", nullable = false)
    private UUID gameId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "spell_id", nullable = false)
    private UUID spellId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false)
    private int unitPrice;

    @Column(name = "total_price", nullable = false)
    private int totalPrice;

    @Column(name = "purchased_at", nullable = false, updatable = false)
    private Instant purchasedAt;

    @Builder(access = AccessLevel.PRIVATE)
    private GameSpellPurchase(UUID gameId, UUID userId, UUID spellId, int quantity, int unitPrice, int totalPrice) {
        this.gameId = gameId;
        this.userId = userId;
        this.spellId = spellId;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.totalPrice = totalPrice;
    }

    public static GameSpellPurchase of(UUID gameId, UUID userId, UUID spellId, int quantity, int unitPrice, int totalPrice) {
        return GameSpellPurchase.builder()
                .gameId(gameId)
                .userId(userId)
                .spellId(spellId)
                .quantity(quantity)
                .unitPrice(unitPrice)
                .totalPrice(totalPrice)
                .build();
    }

    @PrePersist
    protected void onCreate() {
        this.purchasedAt = Instant.now();
    }
}
