package com.lol.beapi.lolbeapi.state.game.impl;

import com.lol.beapi.lolbeapi.state.game.dto.ItemPurchaseRecord;
import com.lol.beapi.lolbeapi.state.game.dto.ItemUsageRecord;
import com.lol.beapi.lolbeapi.state.game.dto.SpellPurchaseRecord;
import com.lol.beapi.lolbeapi.state.game.dto.SpellUsageRecord;
import com.lol.beapi.lolbeapi.state.game.store.ShopStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class InMemoryShopStateStore implements ShopStateStore {

    private final ConcurrentHashMap<UUID, List<ItemPurchaseRecord>> itemPurchases = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, List<SpellPurchaseRecord>> spellPurchases = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, List<ItemUsageRecord>> itemUsages = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, List<SpellUsageRecord>> spellUsages = new ConcurrentHashMap<>();

    @Override
    public void recordItemPurchase(ItemPurchaseRecord record) {
        List<ItemPurchaseRecord> list = itemPurchases.computeIfAbsent(record.gameId(), id -> new ArrayList<>());
        synchronized (list) {
            list.add(record);
        }
    }

    @Override
    public void recordSpellPurchase(SpellPurchaseRecord record) {
        List<SpellPurchaseRecord> list = spellPurchases.computeIfAbsent(record.gameId(), id -> new ArrayList<>());
        synchronized (list) {
            list.add(record);
        }
    }

    @Override
    public void recordItemUsage(ItemUsageRecord record) {
        List<ItemUsageRecord> list = itemUsages.computeIfAbsent(record.gameId(), id -> new ArrayList<>());
        synchronized (list) {
            list.add(record);
        }
    }

    @Override
    public void recordSpellUsage(SpellUsageRecord record) {
        List<SpellUsageRecord> list = spellUsages.computeIfAbsent(record.gameId(), id -> new ArrayList<>());
        synchronized (list) {
            list.add(record);
        }
    }

    @Override
    public int sumItemSpend(UUID gameId, UUID userId) {
        int sum = 0;
        for (ItemPurchaseRecord purchase : snapshotItemPurchases(gameId)) {
            if (purchase.userId().equals(userId)) {
                sum += purchase.totalPrice();
            }
        }
        return sum;
    }

    @Override
    public int sumSpellSpend(UUID gameId, UUID userId) {
        int sum = 0;
        for (SpellPurchaseRecord purchase : snapshotSpellPurchases(gameId)) {
            if (purchase.userId().equals(userId)) {
                sum += purchase.totalPrice();
            }
        }
        return sum;
    }

    @Override
    public Map<UUID, Long> itemQuantities(UUID gameId, UUID userId) {
        Map<UUID, Long> result = new HashMap<>();
        for (ItemPurchaseRecord purchase : snapshotItemPurchases(gameId)) {
            if (purchase.userId().equals(userId)) {
                result.merge(purchase.itemId(), (long) purchase.quantity(), Long::sum);
            }
        }
        return result;
    }

    @Override
    public Map<UUID, Long> spellQuantities(UUID gameId, UUID userId) {
        Map<UUID, Long> result = new HashMap<>();
        for (SpellPurchaseRecord purchase : snapshotSpellPurchases(gameId)) {
            if (purchase.userId().equals(userId)) {
                result.merge(purchase.spellId(), (long) purchase.quantity(), Long::sum);
            }
        }
        return result;
    }

    @Override
    public Map<UUID, Long> itemUsageCounts(UUID gameId, UUID userId) {
        Map<UUID, Long> result = new HashMap<>();
        for (ItemUsageRecord usage : snapshotItemUsages(gameId)) {
            if (usage.fromUserId().equals(userId)) {
                result.merge(usage.itemId(), 1L, Long::sum);
            }
        }
        return result;
    }

    @Override
    public Map<UUID, Long> spellUsageCounts(UUID gameId, UUID userId) {
        Map<UUID, Long> result = new HashMap<>();
        for (SpellUsageRecord usage : snapshotSpellUsages(gameId)) {
            if (usage.userId().equals(userId)) {
                result.merge(usage.spellId(), 1L, Long::sum);
            }
        }
        return result;
    }

    @Override
    public int itemRemaining(UUID gameId, UUID userId, UUID itemId) {
        long purchased = itemQuantities(gameId, userId).getOrDefault(itemId, 0L);
        long used = itemUsageCounts(gameId, userId).getOrDefault(itemId, 0L);
        return (int) (purchased - used);
    }

    @Override
    public int spellRemaining(UUID gameId, UUID userId, UUID spellId) {
        long purchased = spellQuantities(gameId, userId).getOrDefault(spellId, 0L);
        long used = spellUsageCounts(gameId, userId).getOrDefault(spellId, 0L);
        return (int) (purchased - used);
    }

    @Override
    public int distinctItemTypeCount(UUID gameId, UUID userId) {
        return itemQuantities(gameId, userId).size();
    }

    @Override
    public int distinctSpellTypeCount(UUID gameId, UUID userId) {
        return spellQuantities(gameId, userId).size();
    }

    @Override
    public List<ItemPurchaseRecord> getItemPurchase(UUID gameId) {
        return snapshotItemPurchases(gameId);
    }

    @Override
    public List<SpellPurchaseRecord> getSpellPurchase(UUID gameId) {
        return snapshotSpellPurchases(gameId);
    }

    @Override
    public List<ItemUsageRecord> getItemUsages(UUID gameId) {
        return snapshotItemUsages(gameId);
    }

    @Override
    public List<SpellUsageRecord> getSpellUsages(UUID gameId) {
        return snapshotSpellUsages(gameId);
    }

    @Override
    public void clear(UUID gameId) {
        itemPurchases.remove(gameId);
        spellPurchases.remove(gameId);
        itemUsages.remove(gameId);
        spellUsages.remove(gameId);
    }

    private List<ItemPurchaseRecord> snapshotItemPurchases(UUID gameId) {
        List<ItemPurchaseRecord> list = itemPurchases.get(gameId);
        if (list == null) {
            return List.of();
        }
        synchronized (list) {
            return new ArrayList<>(list);
        }
    }

    private List<SpellPurchaseRecord> snapshotSpellPurchases(UUID gameId) {
        List<SpellPurchaseRecord> list = spellPurchases.get(gameId);
        if (list == null) {
            return List.of();
        }
        synchronized (list) {
            return new ArrayList<>(list);
        }
    }

    private List<ItemUsageRecord> snapshotItemUsages(UUID gameId) {
        List<ItemUsageRecord> list = itemUsages.get(gameId);
        if (list == null) {
            return List.of();
        }
        synchronized (list) {
            return new ArrayList<>(list);
        }
    }

    private List<SpellUsageRecord> snapshotSpellUsages(UUID gameId) {
        List<SpellUsageRecord> list = spellUsages.get(gameId);
        if (list == null) {
            return List.of();
        }
        synchronized (list) {
            return new ArrayList<>(list);
        }
    }
}
