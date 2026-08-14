package com.lol.beapi.lolbeapi.state.room.impl;

import com.lol.beapi.lolbeapi.state.common.RedisKeyBuilder;
import com.lol.beapi.lolbeapi.state.room.dto.RoomHostHistoryRecord;
import com.lol.beapi.lolbeapi.state.room.dto.RoomKickRecord;
import com.lol.beapi.lolbeapi.state.room.dto.RoomPlayerState;
import com.lol.beapi.lolbeapi.state.room.dto.RoomState;
import com.lol.beapi.lolbeapi.state.room.index.RoomListChangeIndex;
import com.lol.beapi.lolbeapi.state.room.store.RoomStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

@Component
@Primary
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisRoomStateStore implements RoomStateStore, RoomListChangeIndex {

    private final RedisTemplate<String, Object> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;
    private final GenericJackson2JsonRedisSerializer serializer;

    private static final DefaultRedisScript<Long> ADD_PLAYER_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('EXISTS', KEYS[4]) == 0 then
                return -2
            end
            if redis.call('SISMEMBER', KEYS[1], ARGV[1]) == 1 then
                return 0
            end
            if redis.call('SCARD', KEYS[1]) >= tonumber(ARGV[4]) then
                return -1
            end
            redis.call('SADD', KEYS[1], ARGV[1])
            redis.call('SET', KEYS[2], ARGV[3])
            redis.call('HSET', KEYS[3], ARGV[1], ARGV[2])
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> DEL_IF_VALUE_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) else return 0 end", Long.class
    );

    @Override
    public void saveRoom(RoomState room) {
        redisTemplate.opsForValue().set(RedisKeyBuilder.room(room.id()), room);
        stringRedisTemplate.opsForSet().add(RedisKeyBuilder.roomActive(), room.id().toString());
    }

    @Override
    public Optional<RoomState> getRoom(UUID roomId) {
        return Optional.ofNullable((RoomState) redisTemplate.opsForValue().get(RedisKeyBuilder.room(roomId)));
    }

    @Override
    public Map<UUID, RoomState> getRooms(List<UUID> roomIds) {
        if (roomIds == null || roomIds.isEmpty()) return Map.of();

        List<String> keys = roomIds.stream()
                .map(RedisKeyBuilder::room)
                .collect(Collectors.toList());

        List<Object> values = redisTemplate.opsForValue().multiGet(keys);
        if (values == null) return Map.of();

        Map<UUID, RoomState> result = new HashMap<>();
        for (int i = 0; i < roomIds.size(); i++) {
            if (values.get(i) instanceof RoomState room) {
                result.put(roomIds.get(i), room);
            }
        }
        return result;
    }

    @Override
    public void deleteRoom(UUID roomId) {
        String apKey = RedisKeyBuilder.roomActivePlayers(roomId);
        Set<String> activeUserIds = stringRedisTemplate.opsForSet().members(apKey);
        if (activeUserIds != null) {
            for (String userId : activeUserIds) {
                stringRedisTemplate.execute(
                        DEL_IF_VALUE_SCRIPT,
                        List.of(RedisKeyBuilder.roomUserActive(UUID.fromString(userId))),
                        roomId.toString());
            }
        }

        redisTemplate.delete(List.of(
                apKey,
                RedisKeyBuilder.roomPlayers(roomId),
                RedisKeyBuilder.roomKicks(roomId),
                RedisKeyBuilder.roomHostHistory(roomId),
                RedisKeyBuilder.room(roomId)));

        stringRedisTemplate.opsForSet().remove(RedisKeyBuilder.roomActive(), roomId.toString());
    }

    @Override
    public List<RoomState> getAllActiveRooms() {
        Set<String> roomIds = stringRedisTemplate.opsForSet().members(RedisKeyBuilder.roomActive());
        if (roomIds == null || roomIds.isEmpty()) {
            return List.of();
        }

        List<String> keys = roomIds.stream()
                .map(id -> RedisKeyBuilder.room(UUID.fromString(id)))
                .collect(Collectors.toList());

        List<Object> values = redisTemplate.opsForValue().multiGet(keys);

        if (values == null) return List.of();

        return values.stream()
                .filter(v -> v instanceof RoomState)
                .map(v -> (RoomState) v)
                .collect(Collectors.toList());
    }

    @Override
    public int addPlayerIfNotExists(RoomPlayerState player) {
        RoomState room = (RoomState) redisTemplate.opsForValue().get(RedisKeyBuilder.room(player.roomId()));
        if (room == null) {
            throw new IllegalStateException("플레이어 추가 전 방 상태가 먼저 저장되어 있어야 합니다.");
        }

        String playerJson = new String(serializer.serialize(player), StandardCharsets.UTF_8);
        Long result = stringRedisTemplate.execute(
                ADD_PLAYER_SCRIPT,
                List.of(
                        RedisKeyBuilder.roomActivePlayers(player.roomId()),
                        RedisKeyBuilder.roomUserActive(player.userId()),
                        RedisKeyBuilder.roomPlayers(player.roomId()),
                        RedisKeyBuilder.room(player.roomId())
                ),
                player.userId().toString(),
                playerJson,
                player.roomId().toString(),
                String.valueOf(room.maxPlayers())
        );

        if (result == -2L) {
            throw new IllegalStateException("플레이어 추가 전 방 상태가 먼저 저장되어 있어야 합니다.");
        }

        return result.intValue();
    }

    @Override
    public void savePlayer(RoomPlayerState player) {
        redisTemplate.opsForHash().put(
                RedisKeyBuilder.roomPlayers(player.roomId()), player.userId().toString(), player);

        if (player.leftAt() != null) {
            stringRedisTemplate.opsForSet().remove(RedisKeyBuilder.roomActivePlayers(player.roomId()), player.userId().toString());
            stringRedisTemplate.delete(RedisKeyBuilder.roomUserActive(player.userId()));
        } else {
            stringRedisTemplate.opsForSet().add(RedisKeyBuilder.roomActivePlayers(player.roomId()), player.userId().toString());
            stringRedisTemplate.opsForValue().set(RedisKeyBuilder.roomUserActive(player.userId()), player.roomId().toString());
        }
    }

    @Override
    public Optional<RoomPlayerState> getPlayer(UUID roomId, UUID userId) {
        Boolean active = stringRedisTemplate.opsForSet().isMember(RedisKeyBuilder.roomActivePlayers(roomId), userId.toString());
        if (!Boolean.TRUE.equals(active)) return Optional.empty();

        Object raw = redisTemplate.opsForHash().get(RedisKeyBuilder.roomPlayers(roomId), userId.toString());
        return Optional.ofNullable((RoomPlayerState) raw);
    }

    @Override
    public List<RoomPlayerState> getPlayers(UUID roomId) {
        return redisTemplate.opsForHash().values(RedisKeyBuilder.roomPlayers(roomId)).stream()
                .map(v -> (RoomPlayerState) v)
                .collect(Collectors.toList());
    }

    @Override
    public Map<UUID, Long> getActivePlayerCounts(List<UUID> roomIds) {
        if (roomIds.isEmpty()) return Map.of();

        byte[][] keys = new byte[roomIds.size()][];
        for (int i = 0; i < roomIds.size(); i++) {
            keys[i] = redisTemplate.getStringSerializer().serialize(RedisKeyBuilder.roomPlayers(roomIds.get(i)));
        }

        List<Object> values = redisTemplate.executePipelined((RedisCallback<Object>) connection -> {
            for (byte[] key : keys) {
                connection.hashCommands().hVals(key);
            }
            return null;
        });

        Map<UUID, Long> counts = new HashMap<>();
        for (int i = 0; i < roomIds.size(); i++) {
            long active = ((List<?>) values.get(i)).stream()
                    .map(v -> (RoomPlayerState) v)
                    .filter(player -> player.leftAt() == null)
                    .count();
            counts.put(roomIds.get(i), active);
        }

        return counts;
    }

    @Override
    public Optional<RoomPlayerState> getPlayerByPlayerId(UUID roomId, UUID playerId) {
        return getPlayers(roomId).stream()
                .filter(p -> p.id().equals(playerId))
                .filter(p -> Boolean.TRUE.equals(stringRedisTemplate.opsForSet().isMember(
                        RedisKeyBuilder.roomActivePlayers(roomId), p.userId().toString())))
                .findFirst();
    }

    @Override
    public Optional<UUID> getActiveRoomOfUser(UUID userId) {
        String roomId = stringRedisTemplate.opsForValue().get(RedisKeyBuilder.roomUserActive(userId));
        return roomId == null ? Optional.empty() : Optional.of(UUID.fromString(roomId));
    }

    @Override
    public long incrementAndGetListVersion() {
        Long version = stringRedisTemplate.opsForValue().increment(RedisKeyBuilder.roomListVersion());
        return version == null ? 0L : version;
    }

    @Override
    public long getListVersion() {
        String version = stringRedisTemplate.opsForValue().get(RedisKeyBuilder.roomListVersion());
        return version == null ? 0L : Long.parseLong(version);
    }

    @Override
    public void addKick(RoomKickRecord kick) {
        redisTemplate.opsForHash().put(RedisKeyBuilder.roomKicks(kick.roomId()), kick.userId().toString(), kick);
    }

    @Override
    public boolean isKicked(UUID roomId, UUID userId) {
        return redisTemplate.opsForHash().hasKey(RedisKeyBuilder.roomKicks(roomId), userId.toString());
    }

    @Override
    public List<RoomKickRecord> getKicks(UUID roomId) {
        return redisTemplate.opsForHash().values(RedisKeyBuilder.roomKicks(roomId)).stream()
                .map(v -> (RoomKickRecord) v)
                .collect(Collectors.toList());
    }

    @Override
    public void addHostHistory(RoomHostHistoryRecord history) {
        redisTemplate.opsForList().rightPush(RedisKeyBuilder.roomHostHistory(history.roomId()), history);
    }

    @Override
    public List<RoomHostHistoryRecord> getHostHistories(UUID roomId) {
        List<Object> values = redisTemplate.opsForList().range(RedisKeyBuilder.roomHostHistory(roomId), 0, -1);
        if (values == null) return List.of();

        return values.stream()
                .map(v -> (RoomHostHistoryRecord) v)
                .collect(Collectors.toList());
    }

    @Override
    public void markDirty(UUID roomId, long version) {
        stringRedisTemplate.opsForZSet().add(RedisKeyBuilder.roomDirty(), roomId.toString(), (double) version);
    }

    @Override
    public void trimBelow(long minVersion) {
        stringRedisTemplate.opsForZSet()
                .removeRangeByScore(RedisKeyBuilder.roomDirty(), Double.NEGATIVE_INFINITY, (double) minVersion);
    }

    @Override
    public List<DirtyRoom> getDirtySince(long lastVersion) {
        Set<ZSetOperations.TypedTuple<String>> tuples = stringRedisTemplate.opsForZSet()
                .rangeByScoreWithScores(RedisKeyBuilder.roomDirty(), lastVersion + 1, Double.POSITIVE_INFINITY);

        if (tuples == null || tuples.isEmpty()) return List.of();

        List<DirtyRoom> result = new ArrayList<>(tuples.size());

        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            if (tuple.getValue() == null || tuple.getScore() == null) continue;
            result.add(new DirtyRoom(UUID.fromString(tuple.getValue()), tuple.getScore().longValue()));
        }

        return result;
    }
}
