package com.lol.beapi.lolbeapi.state.room.impl;

import com.lol.beapi.lolbeapi.state.room.dto.RoomHostHistoryRecord;
import com.lol.beapi.lolbeapi.state.room.dto.RoomKickRecord;
import com.lol.beapi.lolbeapi.state.room.dto.RoomPlayerState;
import com.lol.beapi.lolbeapi.state.room.dto.RoomState;
import com.lol.beapi.lolbeapi.state.room.index.RoomListChangeIndex;
import com.lol.beapi.lolbeapi.state.room.store.RoomStateStore;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class InMemoryRoomStateStore implements RoomStateStore, RoomListChangeIndex {

    private final ConcurrentHashMap<UUID, RoomState> rooms = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, ConcurrentHashMap<UUID, RoomPlayerState>> roomPlayers = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, ConcurrentHashMap<UUID, UUID>> activePlayerIds = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, CopyOnWriteArrayList<RoomKickRecord>> roomKicks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, CopyOnWriteArrayList<RoomHostHistoryRecord>> roomHostHistories = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Long> dirty = new ConcurrentHashMap<>();
    private final AtomicLong listVersion = new AtomicLong();

    @Override
    public void saveRoom(RoomState room) {
        rooms.put(room.id(), room);
    }

    @Override
    public Optional<RoomState> getRoom(UUID roomId) {
        return Optional.ofNullable(rooms.get(roomId));
    }

    @Override
    public Map<UUID, RoomState> getRooms(List<UUID> roomIds) {
        Map<UUID, RoomState> result = new HashMap<>();
        for (UUID roomId : roomIds) {
            RoomState room = rooms.get(roomId);
            if (room != null) result.put(roomId, room);
        }
        return result;
    }

    @Override
    public void deleteRoom(UUID roomId) {
        rooms.remove(roomId);
        roomPlayers.remove(roomId);
        activePlayerIds.remove(roomId);
        roomKicks.remove(roomId);
        roomHostHistories.remove(roomId);
    }

    @Override
    public List<RoomState> getAllActiveRooms() {
        return List.copyOf(rooms.values());
    }

    @Override
    public int addPlayerIfNotExists(RoomPlayerState player) {
        RoomState room = rooms.get(player.roomId());
        if (room == null) {
            throw new IllegalStateException("플레이어를 추가하기 전에 방 상태가 먼저 저장되어 있어야 합니다.");
        }

        ConcurrentHashMap<UUID, RoomPlayerState> players = roomPlayers.computeIfAbsent(player.roomId(), id -> new ConcurrentHashMap<>());
        ConcurrentHashMap<UUID, UUID> activePlayers = activePlayerIds.computeIfAbsent(player.roomId(), id -> new ConcurrentHashMap<>());

        synchronized (players) {
            if (activePlayers.containsKey(player.userId())) {
                return 0;
            }

            if (activePlayers.size() >= room.maxPlayers()) {
                return -1;
            }

            players.put(player.userId(), player);
            activePlayers.put(player.userId(), player.id());
            return 1;
        }
    }

    @Override
    public void savePlayer(RoomPlayerState player) {
        ConcurrentHashMap<UUID, RoomPlayerState> players = roomPlayers.computeIfAbsent(player.roomId(), id -> new ConcurrentHashMap<>());
        ConcurrentHashMap<UUID, UUID> activePlayers = activePlayerIds.computeIfAbsent(player.roomId(), id -> new ConcurrentHashMap<>());

        players.put(player.userId(), player);

        if (player.leftAt() == null) {
            activePlayers.put(player.userId(), player.id());
        } else {
            activePlayers.remove(player.userId(), player.id());
        }
    }

    @Override
    public Optional<RoomPlayerState> getPlayer(UUID roomId, UUID userId) {
        ConcurrentHashMap<UUID, UUID> activePlayers = activePlayerIds.get(roomId);
        if (activePlayers == null) {
            return Optional.empty();
        }

        if (!activePlayers.containsKey(userId)) {
            return Optional.empty();
        }

        ConcurrentHashMap<UUID, RoomPlayerState> players = roomPlayers.get(roomId);
        if (players == null) {
            return Optional.empty();
        }

        return Optional.ofNullable(players.get(userId));
    }

    @Override
    public List<RoomPlayerState> getPlayers(UUID roomId) {
        ConcurrentHashMap<UUID, RoomPlayerState> players = roomPlayers.get(roomId);
        if (players == null) {
            return List.of();
        }

        return List.copyOf(players.values());
    }

    @Override
    public Map<UUID, Long> getActivePlayerCounts(List<UUID> roomIds) {
        Map<UUID, Long> counts = new HashMap<>();
        for (UUID roomId : roomIds) {
            long active = getPlayers(roomId).stream()
                    .filter(player -> player.leftAt() == null)
                    .count();
            counts.put(roomId, active);
        }
        return counts;
    }

    @Override
    public Optional<RoomPlayerState> getPlayerByPlayerId(UUID roomId, UUID playerId) {
        ConcurrentHashMap<UUID, RoomPlayerState> players = roomPlayers.get(roomId);
        if (players == null) {
            return Optional.empty();
        }

        ConcurrentHashMap<UUID, UUID> activePlayers = activePlayerIds.get(roomId);
        if (activePlayers == null) {
            return Optional.empty();
        }

        return players.values()
                .stream()
                .filter(p -> playerId.equals(p.id()) && activePlayers.containsKey(p.userId()))
                .findFirst();
    }

    @Override
    public Optional<UUID> getActiveRoomOfUser(UUID userId) {
        for (var roomEntry : activePlayerIds.entrySet()) {
            if (roomEntry.getValue().containsKey(userId)) {
                return Optional.of(roomEntry.getKey());
            }
        }
        return Optional.empty();
    }

    @Override
    public long incrementAndGetListVersion() {
        return listVersion.incrementAndGet();
    }

    @Override
    public long getListVersion() {
        return listVersion.get();
    }

    @Override
    public void addKick(RoomKickRecord kick) {
        roomKicks.computeIfAbsent(kick.roomId(), id -> new CopyOnWriteArrayList<>())
                .add(kick);
    }

    @Override
    public boolean isKicked(UUID roomId, UUID userId) {
        return roomKicks.getOrDefault(roomId, new CopyOnWriteArrayList<>())
                .stream()
                .anyMatch(kick -> kick.userId().equals(userId));
    }

    @Override
    public List<RoomKickRecord> getKicks(UUID roomId) {
        return List.copyOf(roomKicks.getOrDefault(roomId, new CopyOnWriteArrayList<>()));
    }

    @Override
    public void addHostHistory(RoomHostHistoryRecord history) {
        roomHostHistories.computeIfAbsent(history.roomId(), id -> new CopyOnWriteArrayList<>())
                .add(history);
    }

    @Override
    public List<RoomHostHistoryRecord> getHostHistories(UUID roomId) {
        return List.copyOf(roomHostHistories.getOrDefault(roomId, new CopyOnWriteArrayList<>()));
    }

    @Override
    public void markDirty(UUID roomId, long version) {
        dirty.merge(roomId, version, Math::max);
    }

    @Override
    public List<DirtyRoom> getDirtySince(long lastVersion) {
        List<DirtyRoom> result = new ArrayList<>();
        dirty.forEach((roomId, version) -> {
            if (version > lastVersion) result.add(new DirtyRoom(roomId, version));
        });
        return result;
    }

    @Override
    public void trimBelow(long minVersion) {
        dirty.forEach((roomId, version) -> {
            if (version <= minVersion) dirty.remove(roomId, version);
        });
    }
}
