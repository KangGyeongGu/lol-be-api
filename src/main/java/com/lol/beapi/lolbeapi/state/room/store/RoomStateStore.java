package com.lol.beapi.lolbeapi.state.room.store;

import com.lol.beapi.lolbeapi.state.room.dto.RoomHostHistoryRecord;
import com.lol.beapi.lolbeapi.state.room.dto.RoomKickRecord;
import com.lol.beapi.lolbeapi.state.room.dto.RoomPlayerState;
import com.lol.beapi.lolbeapi.state.room.dto.RoomState;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoomStateStore {

    void saveRoom(RoomState room);

    Optional<RoomState> getRoom(UUID roomId);

    void deleteRoom(UUID roomId);

    List<RoomState> getAllActiveRooms();

    int addPlayerIfNotExists(RoomPlayerState player);

    void savePlayer(RoomPlayerState player);

    Optional<RoomPlayerState> getPlayer(UUID roomId, UUID userId);

    List<RoomPlayerState> getPlayers(UUID roomId);

    Optional<RoomPlayerState> getPlayerByPlayerId(UUID roomId, UUID playerId);

    Optional<UUID> getActiveRoomOfUser(UUID userId);

    long incrementAndGetListVersion();

    long getListVersion();

    void addKick(RoomKickRecord kick);

    boolean isKicked(UUID roomId, UUID userId);

    List<RoomKickRecord> getKicks(UUID roomId);

    void addHostHistory(RoomHostHistoryRecord history);

    List<RoomHostHistoryRecord> getHostHistories(UUID roomId);
}
