package com.lol.beapi.lolbeapi.state.game.store;

import com.lol.beapi.lolbeapi.state.game.dto.ItemPurchaseRecord;
import com.lol.beapi.lolbeapi.state.game.dto.ItemUsageRecord;
import com.lol.beapi.lolbeapi.state.game.dto.SpellPurchaseRecord;
import com.lol.beapi.lolbeapi.state.game.dto.SpellUsageRecord;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface ShopStateStore {

    /**
     * 구매 기록
     * */
    void recordItemPurchase(ItemPurchaseRecord record);

    void recordSpellPurchase(SpellPurchaseRecord record);

    /**
     * 사용 기록
     * */
    void recordItemUsage(ItemUsageRecord record);

    void recordSpellUsage(SpellUsageRecord record);

    /**
     * 코인 집계
     * */
    int sumItemSpend(UUID gameId, UUID userId);

    int sumSpellSpend(UUID gameId, UUID userId);

    /**
     * 수량 집계
     * */
    Map<UUID, Long> itemQuantities(UUID gameId, UUID userId);

    Map<UUID, Long> spellQuantities(UUID gameId, UUID userId);

    Map<UUID, Long> itemUsageCounts(UUID gameId, UUID userId);

    Map<UUID, Long> spellUsageCounts(UUID gameId, UUID userId);

    /**
     * 개별 잔여 수량
     * */
    int itemRemaining(UUID gameId, UUID userId, UUID itemId);

    int spellRemaining(UUID gameId, UUID userId, UUID spellId);

    /**
     * 종류 수
     * */
    int distinctItemTypeCount(UUID gameId, UUID userId);

    int distinctSpellTypeCount(UUID gameId, UUID userId);

    /**
     * Write-Back
     * */
    List<ItemPurchaseRecord> getItemPurchase(UUID gameId);

    List<SpellPurchaseRecord> getSpellPurchase(UUID gameId);

    List<ItemUsageRecord> getItemUsages(UUID gameId);

    List<SpellUsageRecord> getSpellUsages(UUID gameId);

    void clear(UUID gameId);
}
