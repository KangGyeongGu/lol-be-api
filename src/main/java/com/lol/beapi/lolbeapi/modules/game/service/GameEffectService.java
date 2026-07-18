package com.lol.beapi.lolbeapi.modules.game.service;

import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import com.lol.beapi.lolbeapi.common.lock.LockManager;
import com.lol.beapi.lolbeapi.modules.catalog.domain.EffectBehavior;
import com.lol.beapi.lolbeapi.modules.catalog.domain.Item;
import com.lol.beapi.lolbeapi.modules.catalog.domain.Spell;
import com.lol.beapi.lolbeapi.modules.catalog.repository.ItemRepository;
import com.lol.beapi.lolbeapi.modules.catalog.repository.SpellRepository;
import com.lol.beapi.lolbeapi.modules.game.domain.GameStage;
import com.lol.beapi.lolbeapi.modules.game.domain.GameType;
import com.lol.beapi.lolbeapi.modules.game.event.GameEventPublisher;
import com.lol.beapi.lolbeapi.modules.game.web.response.GameStateResponse;
import com.lol.beapi.lolbeapi.modules.game.web.response.InventoryResponse;
import com.lol.beapi.lolbeapi.state.game.dto.*;
import com.lol.beapi.lolbeapi.state.game.store.EffectStateStore;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import com.lol.beapi.lolbeapi.state.game.store.ShopStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GameEffectService {

    private final GameStateStore gameStateStore;
    private final EffectStateStore effectStateStore;
    private final ShopStateStore shopStateStore;
    private final ItemRepository itemRepository;
    private final SpellRepository spellRepository;
    private final GameInventoryService gameInventoryService;
    private final GameEventPublisher gameEventPublisher;
    private final GameService gameService;
    private final LockManager lockManager;


    /**
     * 아이템 사용
     * */
    @Transactional(readOnly = true)
    public GameStateResponse useItem(UUID gameId, UUID userId, UUID itemId, UUID targetPlayerId) {
        return lockManager.runWithLock("effect:" + gameId, Duration.ofSeconds(5), () -> {
            requirePlayRanked(gameId);

            // 사용자 참가 여부 검증
            gameStateStore.getGamePlayer(gameId, userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.NOT_GAME_PARTICIPANT));

            // 대상 해석 및 참가 검증
            UUID targetUserId = gameStateStore.getGamePlayerByPlayerId(gameId, targetPlayerId)
                    .map(GamePlayerState::userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.NOT_GAME_PARTICIPANT));

            // 자기 자신에게 사용 불가
            if (targetUserId.equals(userId)) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "자신을 대상으로 아이템을 사용할 수 없습니다.");
            }

            // 유효 아이템 활성 상태 검증
            Item item = itemRepository.findById(itemId)
                    .filter(Item::isActive)
                    .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_FAILED, "해당 아이템을 찾을 수 없습니다."));

            // 보유 수량 검증
            if (gameInventoryService.getItemRemainingCount(gameId, userId, itemId) <= 0) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "보유한 아이템이 없습니다.");
            }

            // 중복 적용 거부 검증
            boolean alreadyApplied = effectStateStore
                    .getActiveItemEffectsForUser(gameId, targetUserId).stream()
                    .anyMatch(effect -> effect.sourceId().equals(itemId));
            if (alreadyApplied) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "이미 적용 중인 효과입니다.");
            }

            // 사용 기록
            Instant now = Instant.now();
            ItemUsageRecord usage = new ItemUsageRecord(UUID.randomUUID(), gameId, userId, targetUserId, itemId, now);
            shopStateStore.recordItemUsage(usage);

            // 보호막 차단
            Optional<ActiveEffectState> shield = effectStateStore.getActiveShield(gameId, targetUserId);
            if (shield.isPresent()) {
                ActiveEffectState blocked = shield.get();
                effectStateStore.removeEffect(gameId, blocked.uniqueId());
                gameEventPublisher.effectRemoved(gameId, blocked.uniqueId().toString(), targetUserId, "BLOCKED", now);
                sendInventorySync(gameId, userId);
                return gameService.getPersonalizedState(gameId, userId);
            }

            // 보호막 없는 경우
            Instant expiresAt = now.plusSeconds(item.getDurationSec());
            ActiveEffectState effect = ActiveEffectState.item(gameId, targetUserId, userId, itemId, usage.id(), now, expiresAt);
            effectStateStore.saveEffect(effect, Duration.ofSeconds(item.getDurationSec()));
            gameEventPublisher.itemEffectApplied(
                    gameId, usage.id().toString(), itemId, userId, targetUserId,
                    item.getDurationSec(), now, expiresAt);

            sendInventorySync(gameId, userId);
            return gameService.getPersonalizedState(gameId, userId);
        });
    }

    /**
     * 스펠 사용
     * */
    @Transactional(readOnly = true)
    public GameStateResponse useSpell(UUID gameId, UUID userId, UUID spellId) {
        return lockManager.runWithLock("effect:" + gameId, Duration.ofSeconds(5), () -> {
            requirePlayRanked(gameId);

            gameStateStore.getGamePlayer(gameId, userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.NOT_GAME_PARTICIPANT));

            Spell spell = spellRepository.findById(spellId)
                    .filter(Spell::isActive)
                    .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_FAILED, "해당 스펠을 찾을 수 없습니다."));

            if (gameInventoryService.getSpellRemainingCount(gameId, userId, spellId) <= 0) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "보유한 스펠이 없습니다.");
            }

            Instant now = Instant.now();
            SpellUsageRecord usage = new SpellUsageRecord(UUID.randomUUID(), gameId, userId, spellId, now);
            shopStateStore.recordSpellUsage(usage);

            EffectBehavior behavior = EffectBehavior.fromIconKey(spell.getIconKey());
            switch (behavior) {
                case SHIELD -> applyShield(gameId, userId, spell, usage, now);
                case CLEANSE -> applyCleanse(gameId, userId, now);
                case TIMED -> applyTimedSpell(gameId, userId, spell, usage, now);
            }

            sendInventorySync(gameId, userId);
            return gameService.getPersonalizedState(gameId, userId);
        });
    }

    /** 스펠 적용: 보호막 */
    private void applyShield(UUID gameId, UUID userId, Spell spell, SpellUsageRecord usage, Instant now) {
        Instant expiresAt = now.plusSeconds(spell.getDurationSec());
        Optional<ActiveEffectState> existing = effectStateStore.getActiveShield(gameId, userId);

        ActiveEffectState shield = existing
                .map(s -> s.withExpiry(now, expiresAt))
                .orElseGet(() -> ActiveEffectState.shield(gameId, userId, spell.getId(), usage.id(), now, expiresAt));

        effectStateStore.saveEffect(shield, Duration.ofSeconds(spell.getDurationSec()));
        gameEventPublisher.spellEffectApplied(gameId, shield.uniqueId().toString(), spell.getId(), userId, spell.getDurationSec(), now, expiresAt);
    }

    /** 스펠 적용: 정화 */
    private void applyCleanse(UUID gameId, UUID userId, Instant now) {
        List<ActiveEffectState> debuffs = effectStateStore.getActiveItemEffectsForUser(gameId, userId);

        for (ActiveEffectState debuff : debuffs) {
            effectStateStore.removeEffect(gameId, debuff.uniqueId());
            gameEventPublisher.effectRemoved(gameId, debuff.uniqueId().toString(), userId, "CLEANSED", now);
        }
    }

    /** 스펠 적용: 기타 스펠 */
    private void applyTimedSpell(UUID gameId, UUID userId, Spell spell, SpellUsageRecord usage, Instant now) {
        Instant expiresAt = now.plusSeconds(spell.getDurationSec());
        ActiveEffectState effect = ActiveEffectState.timedSpell(gameId, userId, spell.getId(), usage.id(), now, expiresAt);
        effectStateStore.saveEffect(effect, Duration.ofSeconds(spell.getDurationSec()));
        gameEventPublisher.spellEffectApplied(gameId, usage.id().toString(), spell.getId(), userId, spell.getDurationSec(), now, expiresAt);
    }

    /**
     * 해당 게임 조회 및 PLAY & RANKED 여부 검증
     * */
    private GameState requirePlayRanked(UUID gameId) {
        GameState gameState = gameStateStore.getGame(gameId)
                .orElseThrow(() -> new BusinessException(ErrorCode.GAME_NOT_FOUND));

        GameStage currentStage = GameStage.valueOf(gameState.stage());
        GameType currentGameType = GameType.valueOf(gameState.gameType());
        if (currentStage != GameStage.PLAY || currentGameType != GameType.RANKED) {
            throw new BusinessException(ErrorCode.INVALID_STAGE_ACTION);
        }

        return gameState;
    }

    /**
     * 사용자 개인 큐로 잔여 수량 변경 내역 알림 전송
     * */
    private void sendInventorySync(UUID gameId, UUID userId) {
        InventoryResponse inventory = gameInventoryService.calculateInventory(gameId, userId);
        gameEventPublisher.inventorySync(gameId, userId, inventory);
    }
}
