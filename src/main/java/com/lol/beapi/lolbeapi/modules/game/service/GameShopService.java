package com.lol.beapi.lolbeapi.modules.game.service;

import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import com.lol.beapi.lolbeapi.modules.catalog.domain.Item;
import com.lol.beapi.lolbeapi.modules.catalog.domain.Spell;
import com.lol.beapi.lolbeapi.modules.catalog.repository.ItemRepository;
import com.lol.beapi.lolbeapi.modules.catalog.repository.SpellRepository;
import com.lol.beapi.lolbeapi.modules.game.config.GameProperties;
import com.lol.beapi.lolbeapi.modules.game.domain.GameStage;
import com.lol.beapi.lolbeapi.modules.game.domain.GameType;
import com.lol.beapi.lolbeapi.modules.game.event.GameEventData;
import com.lol.beapi.lolbeapi.modules.game.event.GameEventPublisher;
import com.lol.beapi.lolbeapi.modules.game.web.request.ShopPurchaseItem;
import com.lol.beapi.lolbeapi.modules.game.web.request.ShopPurchaseRequest;
import com.lol.beapi.lolbeapi.modules.game.web.request.ShopPurchaseSpell;
import com.lol.beapi.lolbeapi.modules.game.web.response.GameStateResponse;
import com.lol.beapi.lolbeapi.modules.game.web.response.InventoryResponse;
import com.lol.beapi.lolbeapi.state.game.dto.GameState;
import com.lol.beapi.lolbeapi.state.game.dto.ItemPurchaseRecord;
import com.lol.beapi.lolbeapi.state.game.dto.SpellPurchaseRecord;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import com.lol.beapi.lolbeapi.state.game.store.ShopStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

import static com.lol.beapi.lolbeapi.modules.game.event.GameEventData.*;

@Service
@RequiredArgsConstructor
public class GameShopService {

    private final GameProperties gameProperties;
    private final GameStateStore gameStateStore;
    private final ShopStateStore shopStateStore;
    private final ItemRepository itemRepository;
    private final SpellRepository spellRepository;
    private final GameInventoryService gameInventoryService;
    private final GameEventPublisher gameEventPublisher;

    @Transactional(readOnly = true)
    public GameStateResponse purchaseShop(UUID gameId, UUID userId, ShopPurchaseRequest request) {
        // (1) item/spell 중 하나 이상 선택 필수는 RequestDTO @Valid 에서 검증

        // (2) 중복 itemId 검증
        Set<String> itemIds = new HashSet<>();
        for (ShopPurchaseItem item : request.items()) {
            if (!itemIds.add(item.itemId())) {
                throw new BusinessException(ErrorCode.DUPLICATED_ITEM);
            }
        }

        // (3) 중복 spellId 검증
        Set<String> spellIds = new HashSet<>();
        for (ShopPurchaseSpell spell : request.spells()) {
            if (!spellIds.add(spell.spellId())) {
                throw new BusinessException(ErrorCode.DUPLICATED_SPELL);
            }
        }

        // (4) 아이템 구매 수량 제한 검증
        for (ShopPurchaseItem item : request.items()) {
            if (item.quantity() > gameProperties.shop().maxItemQuantity()) {
                throw new BusinessException(ErrorCode.MAX_ITEM_QUANTITY);
            }
        }

        // (5) 스펠 구매 수량 제한 검증
        for (ShopPurchaseSpell spell : request.spells()) {
            if (spell.quantity() > gameProperties.shop().maxSpellQuantity()) {
                throw new BusinessException(ErrorCode.MAX_SPELL_QUANTITY);
            }
        }

        // (6) 게임 존재 여부 및 SHOP stage 검증
        GameState game = gameStateStore.getGame(gameId)
                .orElseThrow(() -> new BusinessException(ErrorCode.GAME_NOT_FOUND));
        if (!GameStage.SHOP.name().equals(game.stage())) {
            throw new BusinessException(ErrorCode.INVALID_STAGE_ACTION);
        }

        // (7) 게임 참가 여부 검증
        gameStateStore.getGamePlayer(gameId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_GAME_PARTICIPANT));

        // (8) 아이템 구매 처리
        List<PurchasedItem> purchasedItems = new ArrayList<>();
        Map<UUID, Item> itemsById = new HashMap<>();
        int itemsTotalCost = 0;

        for (ShopPurchaseItem itemReq : request.items()) {
            UUID itemId = UUID.fromString(itemReq.itemId());
            Item item = itemRepository.findById(itemId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_FAILED, "존재하지 않는 아이템: itemId=" + itemId));

            if (!item.isActive()) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "사용 불가능한 아이템: itemId=" + itemId);
            }

            int itemCost = item.getPrice() * itemReq.quantity();
            itemsTotalCost += itemCost;
            itemsById.put(itemId, item);

            purchasedItems.add(new PurchasedItem(itemId.toString(), itemReq.quantity(), item.getPrice(), itemCost));
        }
        Set<UUID> newItemTypes = itemsById.keySet();

        // (9) 스펠 구매처리
        List<PurchasedSpell> purchasedSpells = new ArrayList<>();
        Map<UUID, Spell> spellsById = new HashMap<>();
        int spellsTotalCost = 0;

        for (ShopPurchaseSpell spellReq : request.spells()) {
            UUID spellId = UUID.fromString(spellReq.spellId());
            Spell spell = spellRepository.findById(spellId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_FAILED, "존재하지 않는 스펠: spellId=" + spellId));

            if (!spell.isActive()) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "사용 불가능한 스펠: itemId=" + spellId);
            }

            int spellCost = spell.getPrice() * spellReq.quantity();
            spellsTotalCost += spellCost;
            spellsById.put(spellId, spell);

            purchasedSpells.add(new PurchasedSpell(spellId.toString(), spellReq.quantity(), spell.getPrice(), spellCost));
        }

        Set<UUID> newSpellTypes = spellsById.keySet();

        int totalCost = itemsTotalCost + spellsTotalCost;

        // (10) 코인 잔액 검증
        int currentCoin = gameInventoryService.calculateCoin(gameId, userId);
        if (currentCoin < totalCost) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_COIN);
        }

        // (11) 아이템 종류 수 제한 검증
        if (!newItemTypes.isEmpty()) {
            int currentItemTypeCount = gameInventoryService.getDistinctItemTypeCount(gameId, userId);
            Set<UUID> existingItemTypes = getExistingItemTypes(gameId, userId);
            long newDistinctItemTypes = newItemTypes.stream()
                    .filter(itemId -> !existingItemTypes.contains(itemId))
                    .count();

            if (currentItemTypeCount + newDistinctItemTypes > gameProperties.shop().maxItemTypes()) {
                throw new BusinessException(ErrorCode.MAX_ITEM_LIMIT);
            }
        }

        // (12) 스펠 종류 수 제한 검증
        if (!newSpellTypes.isEmpty()) {
            int currentSpellTypeCount = gameInventoryService.getDistinctSpellTypeCount(gameId, userId);
            Set<UUID> existingSpellTypes = getExistingSpellTypes(gameId, userId);
            long newDistinctSpellTypes = newSpellTypes.stream()
                    .filter(spellId -> !existingSpellTypes.contains(spellId))
                    .count();

            if (currentSpellTypeCount + newDistinctSpellTypes > gameProperties.shop().maxSpellTypes()) {
                throw new BusinessException(ErrorCode.MAX_SPELL_LIMIT);
            }
        }

        // (13) 마감 재검사
        if (game.stageDeadlineAt() != null && !game.stageDeadlineAt().isAfter(Instant.now())) {
            throw new BusinessException(ErrorCode.INVALID_STAGE_ACTION);
        }

        // (14) 단일 구매 제출 가드
        if (!gameStateStore.markShopPurchaseSubmitted(gameId, userId)) {
            throw new BusinessException(ErrorCode.SHOP_PURCHASE_ALREADY_SUBMITTED);
        }

        // (15) 구매 기록 생성
        Instant purchasedAt = Instant.now();
        for (ShopPurchaseItem itemReq : request.items()) {
            UUID itemId = UUID.fromString(itemReq.itemId());
            Item item = itemsById.get(itemId);
            shopStateStore.recordItemPurchase(new ItemPurchaseRecord(
                    UUID.randomUUID(), gameId, userId, itemId, itemReq.quantity(),
                    item.getPrice(), item.getPrice() * itemReq.quantity(), purchasedAt
            ));
        }

        for (ShopPurchaseSpell spellReq : request.spells()) {
            UUID spellId = UUID.fromString(spellReq.spellId());
            Spell spell = spellsById.get(spellId);
            shopStateStore.recordSpellPurchase(new SpellPurchaseRecord(
                    UUID.randomUUID(), gameId, userId, spellId, spellReq.quantity(),
                    spell.getPrice(), spell.getPrice() * spellReq.quantity(), purchasedAt
            ));
        }

        // (16) 이벤트 발행
        gameEventPublisher.gameShopPurchased(gameId, game.roomId(), userId, purchasedItems, purchasedSpells, totalCost, purchasedAt);

        return buildPersonalizedState(game, gameId, userId);
    }

    private Set<UUID> getExistingItemTypes(UUID gameId, UUID userId) {
        return new HashSet<>(shopStateStore.itemQuantities(gameId, userId).keySet());
    }

    private Set<UUID> getExistingSpellTypes(UUID gameId, UUID userId) {
        return new HashSet<>(shopStateStore.spellQuantities(gameId, userId).keySet());
    }

    private GameStateResponse buildPersonalizedState(GameState game, UUID gameId, UUID userId) {
        boolean isRanked = GameType.RANKED.name().equals(game.gameType());
        int coin = isRanked ? gameInventoryService.calculateCoin(gameId, userId) : 0;
        InventoryResponse inventory = isRanked
                ? gameInventoryService.calculateInventory(gameId, userId)
                : InventoryResponse.empty();

        return GameStateResponse.of(game, gameStateStore.getGamePlayers(gameId), coin, inventory);
    }
}
