package com.lol.beapi.lolbeapi.state.game.impl;

import com.lol.beapi.lolbeapi.state.common.RedisKeyBuilder;
import com.lol.beapi.lolbeapi.state.game.dto.GamePlayerState;
import com.lol.beapi.lolbeapi.state.game.dto.GameSnapshot;
import com.lol.beapi.lolbeapi.state.game.dto.GameState;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Component
@Primary
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisGameStateStore implements GameStateStore {

    private final RedisTemplate<String, Object> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public void saveGame(GameState game) {
        redisTemplate.opsForValue().set(RedisKeyBuilder.game(game.id()), game);
        stringRedisTemplate.opsForSet().add(RedisKeyBuilder.gameActive(), game.id().toString());
        stringRedisTemplate.opsForZSet().add(RedisKeyBuilder.gameDue(), game.id().toString(), dueScore(game));
    }

    @Override
    public Optional<GameState> getGame(UUID gameId) {
        return Optional.ofNullable((GameState) redisTemplate.opsForValue().get(RedisKeyBuilder.game(gameId)));
    }

    @Override
    public void deleteGame(UUID gameId) {
        // (1) 활성 게임 목록에서 제거
        stringRedisTemplate.opsForSet().remove(RedisKeyBuilder.gameActive(), gameId.toString());
        stringRedisTemplate.opsForZSet().remove(RedisKeyBuilder.gameDue(), gameId.toString());

        // (2) 해당 게임 객체 및 활성 플레이어 제거
        redisTemplate.delete(List.of(
                RedisKeyBuilder.game(gameId),
                RedisKeyBuilder.gamePlayers(gameId)
        ));

        // (3) 상점 제출 제거
        stringRedisTemplate.delete(RedisKeyBuilder.shopSubmitted(gameId));
    }

    @Override
    public List<UUID> getAllActiveGameIds() {
        Set<String> members = stringRedisTemplate.opsForSet().members(RedisKeyBuilder.gameActive());
        if (members == null || members.isEmpty()) return List.of();

        return members.stream()
                .map(UUID::fromString)
                .collect(Collectors.toList());
    }

    @Override
    public List<UUID> getDueGameIds(Instant now) {
        Set<String> members = stringRedisTemplate.opsForZSet().rangeByScore(RedisKeyBuilder.gameDue(), 0, now.toEpochMilli());
        if (members == null || members.isEmpty()) return List.of();

        return members.stream()
                .map(UUID::fromString)
                .collect(Collectors.toList());
    }

    @Override
    public List<GameSnapshot> getGameSnapshots(List<UUID> gameIds) {
        if (gameIds.isEmpty()) return List.of();

        List<String> gameKeys = gameIds.stream()
                .map(RedisKeyBuilder::game)
                .collect(Collectors.toList());
        List<Object> games = redisTemplate.opsForValue().multiGet(gameKeys);

        byte[][] playerKeys = new byte[gameIds.size()][];
        for (int i = 0; i < gameIds.size(); i++) {
            playerKeys[i] = redisTemplate.getStringSerializer()
                    .serialize(RedisKeyBuilder.gamePlayers(gameIds.get(i)));
        }

        List<Object> playerValues = redisTemplate.executePipelined((RedisCallback<Object>) connection -> {
            for (byte[] key : playerKeys) {
                connection.hashCommands().hVals(key);
            }
            return null;
        });

        List<GameSnapshot> snapshots = new ArrayList<>();
        for (int i = 0; i < gameIds.size(); i++) {
            Object game = games != null ? games.get(i) : null;
            if (game == null) continue;

            List<GamePlayerState> players = ((List<?>) playerValues.get(i)).stream()
                    .map(v -> (GamePlayerState) v)
                    .collect(Collectors.toList());
            snapshots.add(new GameSnapshot((GameState) game, players));
        }

        return snapshots;
    }

    @Override
    public void saveGamePlayer(GamePlayerState player) {
        redisTemplate.opsForHash().put(
                RedisKeyBuilder.gamePlayers(player.gameId()),
                player.userId().toString(),
                player
        );
    }

    @Override
    public void saveGamePlayers(List<GamePlayerState> players) {
        if (players == null || players.isEmpty()) return;

        Map<UUID, Map<String, Object>> byGame = new LinkedHashMap<>();
        for (GamePlayerState player : players) {
            byGame.computeIfAbsent(player.gameId(), k -> new LinkedHashMap<>())
                    .put(player.userId().toString(), player);
        }

        for (Map.Entry<UUID, Map<String, Object>> entry : byGame.entrySet()) {
            redisTemplate.opsForHash().putAll(RedisKeyBuilder.gamePlayers(entry.getKey()), entry.getValue());
        }
    }

    @Override
    public Optional<GamePlayerState> getGamePlayer(UUID gameId, UUID userId) {
        Object raw = redisTemplate.opsForHash().get(
                RedisKeyBuilder.gamePlayers(gameId),
                userId.toString());
        return Optional.ofNullable((GamePlayerState) raw);
    }

    @Override
    public Optional<GamePlayerState> getGamePlayerByPlayerId(UUID gameId, UUID playerId) {
        return getGamePlayers(gameId).stream()
                .filter(p -> p.playerId().equals(playerId))
                .findFirst();
    }

    @Override
    public List<GamePlayerState> getGamePlayers(UUID gameId) {
        return redisTemplate.opsForHash().values(RedisKeyBuilder.gamePlayers(gameId)).stream()
                .map(v -> (GamePlayerState) v)
                .collect(Collectors.toList());
    }

    @Override
    public boolean markShopPurchaseSubmitted(UUID gameId, UUID userId) {
        Long added = stringRedisTemplate.opsForSet().add(
                RedisKeyBuilder.shopSubmitted(gameId),
                userId.toString());

        return Long.valueOf(1L).equals(added);
    }

    private double dueScore(GameState game) {
        Instant due = game.stageDeadlineAt() != null ? game.stageDeadlineAt() : game.createdAt();
        return (due != null ? due : Instant.now()).toEpochMilli();
    }
}
