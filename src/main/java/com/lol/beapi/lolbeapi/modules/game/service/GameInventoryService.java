package com.lol.beapi.lolbeapi.modules.game.service;

import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import com.lol.beapi.lolbeapi.modules.game.web.response.InventoryItemResponse;
import com.lol.beapi.lolbeapi.modules.game.web.response.InventoryResponse;
import com.lol.beapi.lolbeapi.modules.game.web.response.InventorySpellResponse;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import com.lol.beapi.lolbeapi.state.game.store.ShopStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GameInventoryService {

    private final GameStateStore gameStateStore;
    private final ShopStateStore shopStateStore;

    /**
     * 현재 잔여 코인 계산
     * */
    public int calculateCoin(UUID gameId, UUID userId) {
        int coinBefore = gameStateStore.getGamePlayer(gameId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_GAME_PARTICIPANT))
                .coinBefore();
        int itemSpend = shopStateStore.sumItemSpend(gameId, userId);
        int spellSpend = shopStateStore.sumSpellSpend(gameId, userId);
        return coinBefore - itemSpend - spellSpend;
    }

    /**
     * 인벤토리 상세 상태 계산
     * */
    public InventoryResponse calculateInventory(UUID gameId, UUID userId) {
        Map<UUID, Long> itemPurchases = shopStateStore.itemQuantities(gameId, userId);
        Map<UUID, Long> itemUsages = shopStateStore.itemUsageCounts(gameId, userId);

        List<InventoryItemResponse> items = new ArrayList<>();
        for (Map.Entry<UUID, Long> entry : itemPurchases.entrySet()) {
            UUID itemId = entry.getKey();
            long purchased = entry.getValue();
            long used = itemUsages.getOrDefault(itemId, 0L);
            int remaining = (int) (purchased - used);
            if (remaining > 0) {
                items.add(new InventoryItemResponse(itemId.toString(), remaining));
            }
        }

        Map<UUID, Long> spellPurchases = shopStateStore.spellQuantities(gameId, userId);
        Map<UUID, Long> spellUsages = shopStateStore.spellUsageCounts(gameId, userId);

        List<InventorySpellResponse> spells = new ArrayList<>();
        for (Map.Entry<UUID, Long> entry : spellPurchases.entrySet()) {
            UUID spellId = entry.getKey();
            long purchased = entry.getValue();
            long used = spellUsages.getOrDefault(spellId, 0L);
            int remaining = (int) (purchased - used);
            if (remaining > 0) {
                spells.add(new InventorySpellResponse(spellId.toString(), remaining));
            }
        }

        return new InventoryResponse(items, spells);
    }

    /**
     * 아이템/스펠 잔여 수량 확인
     * */
    public int getItemRemainingCount(UUID gameId, UUID userId, UUID itemId) {
        return shopStateStore.itemRemaining(gameId, userId, itemId);
    }

    public int getSpellRemainingCount(UUID gameId, UUID userId, UUID spellId) {
        return shopStateStore.spellRemaining(gameId, userId, spellId);
    }

    /**
     * 아이템/스펠 구매 종류 수
     * */
    public int getDistinctItemTypeCount(UUID gameId, UUID userId) {
        return shopStateStore.distinctItemTypeCount(gameId, userId);
    }

    public int getDistinctSpellTypeCount(UUID gameId, UUID userId) {
        return shopStateStore.distinctSpellTypeCount(gameId, userId);
    }
}
