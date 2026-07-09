package com.lol.beapi.lolbeapi.modules.game.event;

import com.lol.beapi.lolbeapi.modules.game.web.response.GameStateResponse;
import com.lol.beapi.lolbeapi.modules.game.web.response.InventoryResponse;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.lol.beapi.lolbeapi.modules.game.event.GameEventData.*;

public interface GameEventPublisher {

    void gameStageChanged(UUID gameId, UUID roomId, String gameType, String stage,
                          Instant stageStartedAt, Instant stageDeadlineAt, long remainingMs);

    void gameStageChanged(UUID gameID, UUID roomId, String gameType, String stage,
                          Instant stageStartedAt, Instant stageDeadlineAt, long remainingMs, Instant serverTime);

    void gameFinished(UUID gameId, UUID roomId, Instant finishedAt, List<GameFinishedResult> results);

    /**
     * 밴/픽
     * */
    void gameBanSubmitted(UUID gameId, UUID roomId, UUID userId, UUID algorithmId, Instant submittedAt);

    void gameBanFinalized(UUID gameId, UUID roomId, UUID finalBannedAlgorithmId, Instant finalizedAt);

    void gamePickSubmitted(UUID gameId, UUID roomId, UUID userId, UUID algorithmId, Instant submittedAt);

    void gamePickFinalized(UUID gameId, UUID roomId, UUID finalPickedAlgorithmId, Instant finalizedAt);

    /**
     * 샵
     * */
    void gameShopPurchased(UUID gameId, UUID roomId, UUID userId, List<PurchasedItem> items, List<PurchasedSpell> spells, int totalPrice, Instant purchasedAt);

    /**
     * 인벤토리/이벤트
     * */
    void itemEffectApplied(UUID gameId, String effectId, UUID itemId, UUID fromUserId, UUID toUserId, int durationSec, Instant startedAt, Instant purchasedAt);

    void spellEffectApplied(UUID gameId, String effectId, UUID spellId, UUID userId, int durationSec, Instant startedAt, Instant expiresAt);

    void effectRemoved(UUID gameId, String effectId, UUID targetUserId, String reason, Instant removedAt);

    void inventorySync(UUID gameId, UUID userId, InventoryResponse inventory);

    void gameStateSync(UUID gameId, GameStateResponse state, Instant serverTime);

}
