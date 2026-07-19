package com.lol.beapi.lolbeapi.state.game.impl;

import com.lol.beapi.lolbeapi.state.game.dto.GamePlayerState;
import com.lol.beapi.lolbeapi.state.game.dto.GameSnapshot;
import com.lol.beapi.lolbeapi.state.game.dto.GameState;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InMemoryGameStateStore implements GameStateStore {

    private final ConcurrentHashMap<UUID, GameState> games = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, ConcurrentHashMap<UUID, GamePlayerState>> gamePlayers = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, ConcurrentHashMap.KeySetView<UUID, Boolean>> shopPurchaseSubmitted = new ConcurrentHashMap<>();

    @Override
    public void saveGame(GameState game) {
        games.put(game.id(), game);
    }

    @Override
    public Optional<GameState> getGame(UUID gameId) {
        return Optional.ofNullable(games.get(gameId));
    }

    @Override
    public void deleteGame(UUID gameId) {
        games.remove(gameId);
        gamePlayers.remove(gameId);
        shopPurchaseSubmitted.remove(gameId);
    }

    @Override
    public List<UUID> getAllActiveGameIds() {
        return List.copyOf(games.keySet());
    }

    @Override
    public List<UUID> getDueGameIds(Instant now) {
        List<UUID> due = new ArrayList<>();
        for (GameState game : games.values()) {
            Instant deadline = game.stageDeadlineAt();
            if (deadline == null || !deadline.isAfter(now)) {
                due.add(game.id());
            }
        }
        return due;
    }

    @Override
    public List<GameSnapshot> getGameSnapshots(List<UUID> gameIds) {
        List<GameSnapshot> snapshots = new ArrayList<>();
        for (UUID gameId : gameIds) {
            GameState game = games.get(gameId);
            if (game == null) continue;

            snapshots.add(new GameSnapshot(game, getGamePlayers(gameId)));
        }

        return snapshots;
    }

    @Override
    public void saveGamePlayer(GamePlayerState player) {
        gamePlayers.computeIfAbsent(player.gameId(), id -> new ConcurrentHashMap<>())
                .put(player.userId(), player);
    }

    @Override
    public void saveGamePlayers(List<GamePlayerState> players) {
        for (GamePlayerState player : players) {
            saveGamePlayer(player);
        }
    }

    @Override
    public Optional<GamePlayerState> getGamePlayer(UUID gameId, UUID userId) {
        ConcurrentHashMap<UUID, GamePlayerState> players = gamePlayers.get(gameId);
        if (players == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(players.get(userId));
    }

    @Override
    public Optional<GamePlayerState> getGamePlayerByPlayerId(UUID gameId, UUID playerId) {
        ConcurrentHashMap<UUID, GamePlayerState> players = gamePlayers.get(gameId);
        if (players == null) {
            return Optional.empty();
        }
        return players.values().stream()
                .filter(p -> playerId.equals(p.playerId()))
                .findFirst();
    }

    @Override
    public List<GamePlayerState> getGamePlayers(UUID gameId) {
        ConcurrentHashMap<UUID, GamePlayerState> players = gamePlayers.get(gameId);
        if (players == null) {
            return List.of();
        }
        return new ArrayList<>(players.values());
    }

    @Override
    public boolean markShopPurchaseSubmitted(UUID gameId, UUID userId) {
        var submitters = shopPurchaseSubmitted.computeIfAbsent(gameId,
                id -> ConcurrentHashMap.newKeySet());
        return submitters.add(userId);
    }
}
