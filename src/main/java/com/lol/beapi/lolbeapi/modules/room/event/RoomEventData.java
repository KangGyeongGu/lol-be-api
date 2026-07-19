package com.lol.beapi.lolbeapi.modules.room.event;

import com.lol.beapi.lolbeapi.modules.room.web.response.RoomSummaryResponse;

import java.time.Instant;
import java.util.List;

public final class RoomEventData {

    private RoomEventData() {
    }

    public record RoomListChangedEventData(
       List<RoomSummaryResponse> upserts,
       List<RemovedRoom> removed,
       long listVersion
    ) {
    }

    public record RemovedRoom(String roomId, String reason) {
    }

    /**
     * 새 플레이어 입장 시 해당 방 구독자에 브로드캐스트
     * */
    public record RoomPlayerJoinedEventData(String roomId, RoomPlayerSummary player) {
    }

    /**
     * 플레이어 퇴장 시 해당 방 구독자에 브로드캐스트
     * */
    public record RoomPlayerLeftEventData(String roomId, String playerId) {
    }

    /**
     * 플레이어 준비 상태 변경 시 해당 방 구독자에 브로드캐스트
     * */
    public record RoomPlayerReadyEventData(String roomId, String playerId, String status) {
    }

    /**
     * 방장 변경 시 이전 방장 및 새 방장 위임 내역을 해당 방 구독자에 브로드캐스트
     * */
    public record RoomHostChangedEventData(String roomId, String fromPlayerId, String newHostPlayerId, String reason) {
    }

    /**
     * 강퇴당한 플레이어의 개인 큐에 강퇴 사실 전달
     * */
    public record RoomKickedEventData(String roomId, String kickedByPlayerId, Instant kickedAt) {
    }

    /**
     * 게임 시작 시 해당 방 구독자에 브로드캐스트
     * */
    public record RoomGameStartedEventData(String roomId, String gameId, String gameType, String pageRoute,
                                           Instant stageStartedAt, Instant stageDeadlineAt, long remainingMs) {
    }
}
