package com.lol.beapi.lolbeapi.modules.game.event;

import com.lol.beapi.lolbeapi.modules.game.web.response.InventoryResponse;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class GameEventData {

    private GameEventData() {
    }

    public record GameFinishedResult(UUID playerId, String nickname, String result, int rankInGame,
                                     int scoreDelta, int coinBefore, int coinDelta, int finalScoreSnapshot, boolean solved) {
    }

    public record PurchasedItem(String itemId, int quantity, int unitPrice, int totalPrice) {
    }

    public record PurchasedSpell(String spellId, int quantity, int unitPrice, int totalPrice) {
    }

    public record GameStageChangedEventData(String gameId, String roomId, String gameType, String stage,
                                            Instant stageStartedAt, Instant stageDeadlineAt, long remainingMs) {
    }

    public record GameFinishedEventData(String gameId, String roomId, Instant finishedAt, List<ResultData> results) {
        public record ResultData(String playerId, String nickname, String result, int rankInGame,
                                 int scoreDelta, int coinBefore, int coinDelta, int finalScoreSnapshot, boolean solved) {
        }
    }

    public record GameBanSubmittedEventData(String gameId, String roomId, String playerId, String algorithmId, Instant submittedAt) {
    }

    public record GameBanFinalizedEventData(String gameId, String roomId, String finalBannedAlgorithmId, Instant finalizedAt) {
    }

    public record GamePickSubmittedEventData(String gameId, String roomId, String playerId, String algorithmId, Instant submittedAt) {
    }

    public record GamePickFinalizedEventData(String gameId, String roomId, String finalPickedAlgorithmId, Instant finalizedAt) {
    }

    public record GameShopPurchasedEventData(String gameId, String roomId, String playerId, List<PurchasedItem> items, List<PurchasedSpell> spells,
                                             int totalPrice, Instant purchasedAt) {
    }

    public record ItemEffectAppliedEventData(String effectId, String gameId, String itemId, String fromPlayerId, String toPlayerId,
                                             int durationSec, Instant startedAt, Instant expiresAt) {
    }

    public record SpellEffectAppliedEventData(String effectId, String gameId, String spellId, String playerId,
                                              int durationSec, Instant startedAt, Instant expiresAt) {
    }

    public record EffectRemovedEventData(String effectId, String gameId, String targetPlayerId, String reason, Instant removedAt) {
    }

    /**
     * 개인 큐 전용 인벤토리 동기화
     * */
    public record InventorySyncEventData(String gameId, InventoryResponse inventory) {
    }


}
