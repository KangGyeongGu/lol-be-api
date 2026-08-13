package com.lol.beapi.lolbeapi.state.room.store;

import com.lol.beapi.lolbeapi.state.room.dto.RoomHostHistoryRecord;
import com.lol.beapi.lolbeapi.state.room.dto.RoomKickRecord;
import com.lol.beapi.lolbeapi.state.room.dto.RoomPlayerState;
import com.lol.beapi.lolbeapi.state.room.dto.RoomState;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface RoomStateStore {

    /**
     * 방 상태 저장
     * */
    void saveRoom(RoomState room);

    /**
     * 방 상태 조회
     * */
    Optional<RoomState> getRoom(UUID roomId);

    Map<UUID, RoomState> getRooms(List<UUID> roomIds);

    /**
     * 방 및 연관 상태 제거
     * */
    void deleteRoom(UUID roomId);

    /**
     * 현재 활성된 방 전체 목록 조회
     * */
    List<RoomState> getAllActiveRooms();

    /**
     * 방에 참가자 추가 (입장)
     *  1  : 추가 성공
     *  0  : 이미 참가 중
     *  -1 : 정원 초과
     * */
    int addPlayerIfNotExists(RoomPlayerState player);

    /**
     * 참가자 상태 저장 (기존 참가자의 상태 변경 시)
     * */
    void savePlayer(RoomPlayerState player);

    /**
     * 특정 참가자 상태 조회 (userId 기반)
     * */
    Optional<RoomPlayerState> getPlayer(UUID roomId, UUID userId);

    /**
     * 해당 방의 모든 참가자 상태 조회
     * */
    List<RoomPlayerState> getPlayers(UUID roomId);

    /**
     * 여러 방의 활성 참가자 수 일괄 조회
     * */
    Map<UUID, Long> getActivePlayerCounts(List<UUID> roomIds);

    /**
     * 특정 참가자 상태 조회 (playerId 기반)
     * */
    Optional<RoomPlayerState> getPlayerByPlayerId(UUID roomId, UUID playerId);

    /**
     * 유저가 현재 참가 중인 방의 roomId 조회
     * */
    Optional<UUID> getActiveRoomOfUser(UUID userId);

    /**
     * 방 목록 버전 관리
     * */
    long incrementAndGetListVersion();

    long getListVersion();

    /**
     * 강퇴 관리
     * */
    void addKick(RoomKickRecord kick);

    boolean isKicked(UUID roomId, UUID userId);

    List<RoomKickRecord> getKicks(UUID roomId);

    /**
     * 해당 방의 방장 관리
     * */
    void addHostHistory(RoomHostHistoryRecord history);

    List<RoomHostHistoryRecord> getHostHistories(UUID roomId);
}
