package com.lol.beapi.lolbeapi.modules.room.service;

import com.lol.beapi.lolbeapi.common.lock.LockManager;
import com.lol.beapi.lolbeapi.modules.game.domain.ConnectionStatus;
import com.lol.beapi.lolbeapi.modules.room.domain.ParticipantStatus;
import com.lol.beapi.lolbeapi.state.game.dto.GamePlayerState;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import com.lol.beapi.lolbeapi.state.room.dto.RoomPlayerState;
import com.lol.beapi.lolbeapi.state.room.dto.RoomState;
import com.lol.beapi.lolbeapi.state.room.store.RoomStateStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RoomPresenceService {

    private final RoomStateStore roomStateStore;
    private final RoomService roomService;
    private final GameStateStore gameStateStore;
    private final LockManager lockManager;

    /**
     * 유저 연결 유실 시 DISCONNECTED soft marking.
     * */
    @Transactional
    public void markDisconnected(UUID userId) {
        roomStateStore.getActiveRoomOfUser(userId).ifPresent(roomId ->
                lockManager.runWithLock("room:" + roomId, Duration.ofSeconds(5), () -> {
                    roomStateStore.getPlayer(roomId, userId).ifPresent(player -> {
                        RoomPlayerState disconnected = new RoomPlayerState(
                                player.id(), player.roomId(), player.userId(),
                                ParticipantStatus.DISCONNECTED, player.joinedAt(), player.leftAt(), Instant.now()
                        );
                        roomStateStore.savePlayer(disconnected);
                        reflectGameConnection(roomId, userId, ConnectionStatus.DISCONNECTED);
                    });
                })
        );
    }

    /**
     * 유저 재접속 시 UNREADY 상태로 복구.
     * */
    @Transactional
    public void markConnected(UUID userId) {
        roomStateStore.getActiveRoomOfUser(userId).ifPresent(roomId ->
                lockManager.runWithLock("room:" + roomId, Duration.ofSeconds(5), () -> {
                    roomStateStore.getPlayer(roomId, userId).ifPresent(player -> {
                        if (player.participantStatus() != ParticipantStatus.DISCONNECTED) {
                            return;
                        }
                        RoomPlayerState reconnected = new RoomPlayerState(
                                player.id(), player.roomId(), player.userId(),
                                ParticipantStatus.UNREADY, player.joinedAt(), player.leftAt(), null);
                        roomStateStore.savePlayer(reconnected);
                        reflectGameConnection(roomId, userId, ConnectionStatus.CONNECTED);
                    });
                })
        );
    }

    /**
     * 연결 유실 후 타임 아웃 시 제거 처리.
     * */
    public void cleanupDisconnected(Duration timeout) {
        Instant threshold = Instant.now().minus(timeout);

        record Target(UUID roomId, UUID userId) {}
        List<Target> targets = new ArrayList<>();

        for (RoomState room : roomStateStore.getAllActiveRooms()) {
            // 인게임 플레이 중인 참가자의 AFK는 제외 (게임 종료 정산 단계에서 처리)
            if (room.activeGameId() != null) {
                continue;
            }

            for (RoomPlayerState player : roomStateStore.getPlayers(room.id())) {
                if (player.leftAt() == null && player.disconnectedAt() != null && player.disconnectedAt().isBefore(threshold)) {
                    targets.add(new Target(room.id(), player.userId()));
                }
            }
        }

        for (Target target : targets) {
            try {
                roomService.leaveRoom(target.roomId(), target.userId());
            } catch (Exception ex) {
                log.warn("끊긴 참가자 정리 실패: roomId={}, userId={}", target.roomId(), target.userId(), ex);
            }
        }
    }

    private void reflectGameConnection(UUID roomId, UUID userId, ConnectionStatus status) {
        UUID gameId = roomStateStore.getRoom(roomId).map(RoomState::activeGameId).orElse(null);
        if (gameId == null) {
            return;
        }

        gameStateStore.getGamePlayer(gameId, userId).ifPresent(gp -> {
            GamePlayerState updated = new GamePlayerState(
                    gp.id(), gp.playerId(), gp.gameId(), gp.userId(), status.name(),
                    gp.scoreBefore(), gp.coinBefore(), gp.scoreAfter(), gp.scoreDelta(), gp.result());
            gameStateStore.saveGamePlayer(updated);
        });
    }
}
