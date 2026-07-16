package com.lol.beapi.lolbeapi.state.game.impl;

import com.lol.beapi.lolbeapi.state.common.RedisKeyBuilder;
import com.lol.beapi.lolbeapi.state.game.dto.ItemPurchaseRecord;
import com.lol.beapi.lolbeapi.state.game.dto.ItemUsageRecord;
import com.lol.beapi.lolbeapi.state.game.dto.SpellPurchaseRecord;
import com.lol.beapi.lolbeapi.state.game.dto.SpellUsageRecord;
import com.lol.beapi.lolbeapi.state.game.store.ShopStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@Primary
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisShopStateStore implements ShopStateStore {

    private final RedisTemplate<String, Object> redisTemplate;

    @Override
    public void recordItemPurchase(ItemPurchaseRecord record) {
        redisTemplate.opsForList().rightPush(RedisKeyBuilder.itemPurchases(record.gameId()), record);
    }

    @Override
    public void recordSpellPurchase(SpellPurchaseRecord record) {
        redisTemplate.opsForList().rightPush(RedisKeyBuilder.spellPurchases(record.gameId()), record);
    }

    @Override
    public void recordItemUsage(ItemUsageRecord record) {
        redisTemplate.opsForList().rightPush(RedisKeyBuilder.itemUsages(record.gameId()), record);
    }

    @Override
    public void recordSpellUsage(SpellUsageRecord record) {
        redisTemplate.opsForList().rightPush(RedisKeyBuilder.spellUsages(record.gameId()), record);
    }

    @Override
    public int sumItemSpend(UUID gameId, UUID userId) {
        int sum = 0;
        for (ItemPurchaseRecord purchase : getItemPurchase(gameId)) {
            if (purchase.userId().equals(userId)) {
                sum += purchase.totalPrice();
            }
        }
        return sum;
    }

    @Override
    public int sumSpellSpend(UUID gameId, UUID userId) {
        int sum = 0;
        for (SpellPurchaseRecord purchase : getSpellPurchase(gameId)) {
            if (purchase.userId().equals(userId)) {
                sum += purchase.totalPrice();
            }
        }
        return sum;
    }

    @Override
    public Map<UUID, Long> itemQuantities(UUID gameId, UUID userId) {
        Map<UUID, Long> result = new HashMap<>();
        for (ItemPurchaseRecord purchase : getItemPurchase(gameId)) {
            if (purchase.userId().equals(userId)) {
                result.merge(purchase.itemId(), (long) purchase.quantity(), Long::sum);
            }
        }
        return result;
    }

    @Override
    public Map<UUID, Long> spellQuantities(UUID gameId, UUID userId) {
        Map<UUID, Long> result = new HashMap<>();
        for (SpellPurchaseRecord purchase : getSpellPurchase(gameId)) {
            if (purchase.userId().equals(userId)) {
                result.merge(purchase.spellId(), (long) purchase.quantity(), Long::sum);
            }
        }
        return result;
    }

    @Override
    public Map<UUID, Long> itemUsageCounts(UUID gameId, UUID userId) {
        Map<UUID, Long> result = new HashMap<>();
        for (ItemUsageRecord usage : getItemUsages(gameId)) {
            if (usage.fromUserId().equals(userId)) {
                result.merge(usage.itemId(), 1L, Long::sum);
            }
        }
        return result;
    }

    @Override
    public Map<UUID, Long> spellUsageCounts(UUID gameId, UUID userId) {
        Map<UUID, Long> result = new HashMap<>();
        for (SpellUsageRecord usage : getSpellUsages(gameId)) {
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
        List<Object> raw = redisTemplate.opsForList().range(RedisKeyBuilder.itemPurchases(gameId), 0, -1);
        if (raw == null || raw.isEmpty()) return List.of();

        return raw.stream()
                .map(v -> (ItemPurchaseRecord) v)
                .toList();
    }

    @Override
    public List<SpellPurchaseRecord> getSpellPurchase(UUID gameId) {
        List<Object> raw = redisTemplate.opsForList().range(RedisKeyBuilder.spellPurchases(gameId), 0, -1);
        if (raw == null || raw.isEmpty()) return List.of();

        return raw.stream()
                .map(v -> (SpellPurchaseRecord) v)
                .toList();
    }

    @Override
    public List<ItemUsageRecord> getItemUsages(UUID gameId) {
        List<Object> raw = redisTemplate.opsForList().range(RedisKeyBuilder.itemUsages(gameId), 0, -1);
        if (raw == null || raw.isEmpty()) return List.of();

        return raw.stream()
                .map(v -> (ItemUsageRecord) v)
                .toList();
    }

    @Override
    public List<SpellUsageRecord> getSpellUsages(UUID gameId) {
        List<Object> raw = redisTemplate.opsForList().range(RedisKeyBuilder.spellUsages(gameId), 0, -1);
        if (raw == null || raw.isEmpty()) return List.of();

        return raw.stream()
                .map(v -> (SpellUsageRecord) v)
                .toList();
    }

    @Override
    public void clear(UUID gameId) {
        redisTemplate.delete(List.of(
                RedisKeyBuilder.itemPurchases(gameId),
                RedisKeyBuilder.spellPurchases(gameId),
                RedisKeyBuilder.itemUsages(gameId),
                RedisKeyBuilder.spellUsages(gameId)));
    }
}
