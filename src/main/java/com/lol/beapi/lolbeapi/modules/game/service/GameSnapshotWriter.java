package com.lol.beapi.lolbeapi.modules.game.service;

import com.lol.beapi.lolbeapi.modules.game.domain.ItemUsage;
import com.lol.beapi.lolbeapi.modules.game.domain.SpellUsage;
import com.lol.beapi.lolbeapi.modules.game.repository.ItemUsageRepository;
import com.lol.beapi.lolbeapi.modules.game.repository.SpellUsageRepository;
import com.lol.beapi.lolbeapi.state.game.dto.ItemUsageRecord;
import com.lol.beapi.lolbeapi.state.game.dto.SpellUsageRecord;
import com.lol.beapi.lolbeapi.state.game.store.ShopStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GameSnapshotWriter {

    private final ShopStateStore shopStateStore;
    private final ItemUsageRepository itemUsageRepository;
    private final SpellUsageRepository spellUsageRepository;

    @Transactional
    public void flushUsages(UUID gameId) {
        for (ItemUsageRecord itemUsage : shopStateStore.getItemUsages(gameId)) {
            if (!itemUsageRepository.existsById(itemUsage.id())) {
                itemUsageRepository.save(ItemUsage.of(
                        itemUsage.id(), itemUsage.gameId(), itemUsage.fromUserId(), itemUsage.toUserId(), itemUsage.itemId(), itemUsage.usedAt()));
            }
        }

        for (SpellUsageRecord spellUsage : shopStateStore.getSpellUsages(gameId)) {
            if (!spellUsageRepository.existsById(spellUsage.id())) {
                spellUsageRepository.save(SpellUsage.of(
                        spellUsage.id(), spellUsage.gameId(), spellUsage.userId(), spellUsage.spellId(), spellUsage.usedAt()));
            }
        }

    }
}
