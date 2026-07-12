package com.lol.beapi.lolbeapi.state.game.impl;

import com.lol.beapi.lolbeapi.state.game.dto.GameBanRecord;
import com.lol.beapi.lolbeapi.state.game.dto.GamePickRecord;
import com.lol.beapi.lolbeapi.state.game.store.BanPickStateStore;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InMemoryBanPickStateStore implements BanPickStateStore {

    private final ConcurrentHashMap<UUID, ConcurrentHashMap.KeySetView<UUID, Boolean>> banSubmitted = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, ConcurrentHashMap.KeySetView<UUID, Boolean>> pickSubmitted = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, List<GameBanRecord>> bans = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, List<GamePickRecord>> picks = new ConcurrentHashMap<>();

    @Override
    public boolean markBanSubmitted(UUID gameId, UUID userId) {
        var submitters = banSubmitted.computeIfAbsent(gameId, id -> ConcurrentHashMap.newKeySet());
        return submitters.add(userId);
    }

    @Override
    public boolean markPickSubmitted(UUID gameId, UUID userId) {
        var submitters = pickSubmitted.computeIfAbsent(gameId, id -> ConcurrentHashMap.newKeySet());
        return submitters.add(userId);
    }

    @Override
    public void saveBan(GameBanRecord ban) {
        List<GameBanRecord> list = bans.computeIfAbsent(ban.gameId(), id -> new ArrayList<>());
        synchronized (list) {
            list.add(ban);
        }
    }

    @Override
    public List<GameBanRecord> getBans(UUID gameId) {
        List<GameBanRecord> list = bans.get(gameId);
        if (list == null) {
            return List.of();
        }
        synchronized (list) {
            return new ArrayList<>(list);
        }
    }

    @Override
    public void savePick(GamePickRecord pick) {
        List<GamePickRecord> list = picks.computeIfAbsent(pick.gameId(), id -> new ArrayList<>());
        synchronized (list) {
            list.add(pick);
        }
    }

    @Override
    public List<GamePickRecord> getPicks(UUID gameId) {
        List<GamePickRecord> list = picks.get(gameId);
        if (list == null) {
            return List.of();
        }
        synchronized (list) {
            return new ArrayList<>(list);
        }
    }

    @Override
    public void clear(UUID gameId) {
        banSubmitted.remove(gameId);
        pickSubmitted.remove(gameId);
        bans.remove(gameId);
        picks.remove(gameId);
    }
}
