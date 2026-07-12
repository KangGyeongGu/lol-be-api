package com.lol.beapi.lolbeapi.modules.game.event;

import com.lol.beapi.lolbeapi.common.event.EventPublisher;
import com.lol.beapi.lolbeapi.common.event.EventType;
import com.lol.beapi.lolbeapi.modules.game.web.response.GameStateResponse;
import com.lol.beapi.lolbeapi.modules.game.web.response.InventoryResponse;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.lol.beapi.lolbeapi.modules.game.event.GameEventData.*;

@Component
@RequiredArgsConstructor
public class StompGameEventPublisher implements GameEventPublisher {

    private static final String TOPIC_GAME = "/topic/games/%s";
    private static final String QUEUE_INVENTORY = "/queue/inventory";

    private final EventPublisher eventPublisher;
    private final GameStateStore gameStateStore;

    @Override
    public void gameStageChanged(UUID gameId, UUID roomId, String gameType, String stage, Instant stageStartedAt, Instant stageDeadlineAt, long remainingMs) {
        var data = new GameStageChangedEventData(
                gameId.toString(), roomId.toString(), gameType, stage,
                stageStartedAt, stageDeadlineAt, remainingMs);
        eventPublisher.broadcast(gameTopic(gameId), EventType.GAME_STAGE_CHANGED, data);
    }

    @Override
    public void gameStageChanged(UUID gameId, UUID roomId, String gameType, String stage, Instant stageStartedAt, Instant stageDeadlineAt, long remainingMs, Instant serverTime) {
        var data = new GameStageChangedEventData(
                gameId.toString(), roomId.toString(), gameType, stage,
                stageStartedAt, stageDeadlineAt, remainingMs);
        eventPublisher.broadcast(gameTopic(gameId), EventType.GAME_STAGE_CHANGED, data, serverTime);
    }

    @Override
    public void gameFinished(UUID gameId, UUID roomId, Instant finishedAt, List<GameFinishedResult> results) {
        var resultData = results.stream()
                .map(r -> new GameFinishedEventData.ResultData(
                        r.playerId().toString(), r.nickname(), r.result(),
                        r.rankInGame(), r.scoreDelta(), r.coinBefore(),
                        r.coinDelta(), r.finalScoreSnapshot(), r.solved()))
                .toList();
        var data = new GameFinishedEventData(gameId.toString(), roomId.toString(), finishedAt, resultData);
        eventPublisher.broadcast(gameTopic(gameId), EventType.GAME_FINISHED, data);
    }

    @Override
    public void gameBanSubmitted(UUID gameId, UUID roomId, UUID userId, UUID algorithmId, Instant submittedAt) {
        var data = new GameBanSubmittedEventData(
                gameId.toString(), roomId.toString(), resolvePlayerId(gameId, userId), algorithmId.toString(), submittedAt);
        eventPublisher.broadcast(gameTopic(gameId), EventType.GAME_BAN_SUBMITTED, data);
    }

    @Override
    public void gameBanFinalized(UUID gameId, UUID roomId, UUID finalBannedAlgorithmId, Instant finalizedAt) {
        var data = new GameBanFinalizedEventData(
                gameId.toString(), roomId.toString(), finalBannedAlgorithmId.toString(), finalizedAt);
        eventPublisher.broadcast(gameTopic(gameId), EventType.GAME_BAN_FINALIZED, data);
    }

    @Override
    public void gamePickSubmitted(UUID gameId, UUID roomId, UUID userId, UUID algorithmId, Instant submittedAt) {
        var data = new GamePickSubmittedEventData(
                gameId.toString(), roomId.toString(), resolvePlayerId(gameId, userId), algorithmId.toString(), submittedAt);
        eventPublisher.broadcast(gameTopic(gameId), EventType.GAME_PICK_SUBMITTED, data);
    }

    @Override
    public void gamePickFinalized(UUID gameId, UUID roomId, UUID finalPickedAlgorithmId, Instant finalizedAt) {
        var data = new GamePickFinalizedEventData(
                gameId.toString(), roomId.toString(), finalPickedAlgorithmId.toString(), finalizedAt);
        eventPublisher.broadcast(gameTopic(gameId), EventType.GAME_PICK_FINALIZED, data);
    }

    @Override
    public void gameShopPurchased(UUID gameId, UUID roomId, UUID userId, List<PurchasedItem> items, List<PurchasedSpell> spells,
                                  int totalPrice, Instant purchasedAt) {
        var data = new GameShopPurchasedEventData(
                gameId.toString(), roomId.toString(), resolvePlayerId(gameId, userId),
                items, spells, totalPrice, purchasedAt);
        eventPublisher.broadcast(gameTopic(gameId), EventType.GAME_SHOP_PURCHASED, data);
    }

    @Override
    public void itemEffectApplied(UUID gameId, String effectId, UUID itemId, UUID fromUserId, UUID toUserId,
                                  int durationSec, Instant startedAt, Instant expiresAt) {
        var data = new ItemEffectAppliedEventData(
                effectId, gameId.toString(), itemId.toString(),
                resolvePlayerId(gameId, fromUserId), resolvePlayerId(gameId, toUserId),
                durationSec, startedAt, expiresAt);
        eventPublisher.broadcast(gameTopic(gameId), EventType.ITEM_EFFECT_APPLIED, data);
    }

    @Override
    public void spellEffectApplied(UUID gameId, String effectId, UUID spellId, UUID userId, int durationSec, Instant startedAt, Instant expiresAt) {
        var data = new SpellEffectAppliedEventData(
                effectId, gameId.toString(), spellId.toString(),
                resolvePlayerId(gameId, userId), durationSec, startedAt, expiresAt);
        eventPublisher.broadcast(gameTopic(gameId), EventType.SPELL_EFFECT_APPLIED, data);
    }

    @Override
    public void effectRemoved(UUID gameId, String effectId, UUID targetUserId, String reason, Instant removedAt) {
        var data = new EffectRemovedEventData(
                effectId, gameId.toString(), resolvePlayerId(gameId, targetUserId), reason, removedAt);
        eventPublisher.broadcast(gameTopic(gameId), EventType.EFFECT_REMOVED, data);
    }

    @Override
    public void inventorySync(UUID gameId, UUID userId, InventoryResponse inventory) {
        var data = new InventorySyncEventData(gameId.toString(), inventory);
        eventPublisher.sendToUser(userId.toString(), QUEUE_INVENTORY, EventType.INVENTORY_SYNC, data);
    }

    @Override
    public void gameStateSync(UUID gameId, GameStateResponse state, Instant serverTime) {
        eventPublisher.broadcast(gameTopic(gameId) + "/state", EventType.GAME_STATE_SYNC, state, serverTime);
    }

    private String gameTopic(UUID gameId) {
        return String.format(TOPIC_GAME, gameId);
    }

    private String resolvePlayerId(UUID gameId, UUID userId) {
        return gameStateStore.getGamePlayer(gameId, userId)
                .map(player -> player.playerId().toString())
                .orElse(userId.toString());
    }
}
