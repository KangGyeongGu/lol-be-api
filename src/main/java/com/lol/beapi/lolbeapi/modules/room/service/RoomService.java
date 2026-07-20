package com.lol.beapi.lolbeapi.modules.room.service;

import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import com.lol.beapi.lolbeapi.common.lock.LockManager;
import com.lol.beapi.lolbeapi.modules.game.domain.GameType;
import com.lol.beapi.lolbeapi.modules.game.service.GameParticipant;
import com.lol.beapi.lolbeapi.modules.game.service.GameService;
import com.lol.beapi.lolbeapi.modules.room.domain.HostChangeReason;
import com.lol.beapi.lolbeapi.modules.room.domain.ParticipantStatus;
import com.lol.beapi.lolbeapi.modules.room.event.RoomEventPublisher;
import com.lol.beapi.lolbeapi.modules.room.event.RoomPlayerSummary;
import com.lol.beapi.lolbeapi.modules.room.web.request.CreateRoomRequest;
import com.lol.beapi.lolbeapi.modules.room.web.response.RoomDetailResponse;
import com.lol.beapi.lolbeapi.modules.room.web.response.RoomSummaryResponse;
import com.lol.beapi.lolbeapi.modules.user.repository.UserRepository;
import com.lol.beapi.lolbeapi.state.room.dto.RoomHostHistoryRecord;
import com.lol.beapi.lolbeapi.state.room.dto.RoomKickRecord;
import com.lol.beapi.lolbeapi.state.room.dto.RoomPlayerState;
import com.lol.beapi.lolbeapi.state.room.dto.RoomState;
import com.lol.beapi.lolbeapi.state.room.store.RoomStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RoomService {

    private final RoomStateStore roomStateStore;
    private final RoomEventPublisher roomEventPublisher;
    private final GameService gameService;
    private final UserRepository userRepository;
    private final LockManager lockManager;

    @Transactional
    public RoomDetailResponse createRoom(UUID hostUserId, CreateRoomRequest request) {
        return lockManager.runWithLock("user:" + hostUserId, Duration.ofSeconds(5), () -> {
            userRepository.findById(hostUserId)
                    .filter(u -> u.getActiveGameId() != null)
                    .ifPresent(u -> {
                        throw new BusinessException(ErrorCode.ALREADY_IN_GAME);
                    });

            roomStateStore.getActiveRoomOfUser(hostUserId)
                    .ifPresent(activeRoomId -> {
                        throw new BusinessException(ErrorCode.ALREADY_IN_ROOM);});

            RoomState room = request.toStateDto(hostUserId);
            UUID roomId = room.id();
            Instant now = room.createdAt();
            roomStateStore.saveRoom(room);

            RoomPlayerState host = new RoomPlayerState(UUID.randomUUID(), roomId, hostUserId, ParticipantStatus.UNREADY, now, null, null);
            roomStateStore.addPlayerIfNotExists(host);

            roomStateStore.addHostHistory(new RoomHostHistoryRecord(roomId, null, hostUserId, HostChangeReason.INITIAL, now));

            long version = roomStateStore.incrementAndGetListVersion();

            RoomSummaryResponse summary = RoomSummaryResponse.from(room, 1);
            roomEventPublisher.roomListUpsert(summary, version);

            return buildRoomDetailResponse(roomId);
        });
    }

    @Transactional
    public RoomDetailResponse joinRoom(UUID roomId, UUID userId) {
        return lockManager.runWithLock("room:" + roomId, Duration.ofSeconds(5), () -> {
            RoomState room = roomStateStore.getRoom(roomId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.ROOM_NOT_FOUND));

            // 해당 방에서 유저가 강퇴당한 기록이 있는지 검증
            if (roomStateStore.isKicked(roomId, userId)) {
                throw new BusinessException(ErrorCode.KICKED_USER);
            }

            // 유저가 이미 다른 게임에 참가 중인 상태인지 검증
            userRepository.findById(userId)
                    .filter(u -> u.getActiveGameId() != null)
                    .ifPresent(activeRoomId -> {
                        throw new BusinessException(ErrorCode.ALREADY_IN_GAME);
                    });

            // 유저가 이미 다른 방에 참가 중인 상태인지 검증
            roomStateStore.getActiveRoomOfUser(userId)
                    .filter(activeRoomId -> !activeRoomId.equals(roomId))
                    .ifPresent(activeRoomId -> {
                        throw new BusinessException(ErrorCode.ALREADY_IN_ROOM);
                    });

            RoomPlayerState player = new RoomPlayerState(UUID.randomUUID(), roomId, userId, ParticipantStatus.UNREADY, Instant.now(), null, null);

            int result = roomStateStore.addPlayerIfNotExists(player);
            if (result == -1) {
                throw new BusinessException(ErrorCode.ROOM_FULL);
            }

            if (result == 1) {
                long version = roomStateStore.incrementAndGetListVersion();
                long currentPlayers = activePlayerCount(roomId);

                roomEventPublisher.roomPlayerJoined(
                        roomId,
                        new RoomPlayerSummary(
                                player.id().toString(),
                                player.participantStatus().name(),
                                player.joinedAt())
                );

                roomEventPublisher.roomListUpsert(
                        RoomSummaryResponse.from(room, currentPlayers), version
                );
            }

            return buildRoomDetailResponse(roomId);
        });
    }

    @Transactional
    public RoomDetailResponse leaveRoom(UUID roomId, UUID userId) {
        return lockManager.runWithLock("room:" + roomId, Duration.ofSeconds(5), () -> {
            RoomState room = roomStateStore.getRoom(roomId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.ROOM_NOT_FOUND));

            RoomPlayerState player = roomStateStore.getPlayer(roomId, userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.PLAYER_NOT_IN_ROOM));

            // 유저 퇴장
            Instant now = Instant.now();
            RoomPlayerState leaving = new RoomPlayerState(
                    player.id(),
                    player.roomId(),
                    player.userId(),
                    player.participantStatus(),
                    player.joinedAt(),
                    now,
                    player.disconnectedAt()
            );
            roomStateStore.savePlayer(leaving);

            List<RoomPlayerState> remaining = roomStateStore.getPlayers(roomId)
                    .stream()
                    .filter(member -> member.leftAt() == null)
                    .toList();

            // 퇴장 후 방 인원이 0명이면 방 삭제
            if (remaining.isEmpty()) {
                roomStateStore.deleteRoom(roomId);
                long version = roomStateStore.incrementAndGetListVersion();
                roomEventPublisher.roomListRemoved(roomId, version, "EMPTY");
                return null;
            }

            // 퇴장한 유저가 방장이었을 경우 랜덤 위임
            if (room.hostUserId().equals(userId)) {
                UUID nextHost = remaining.stream()
                        .min(Comparator.comparing(RoomPlayerState::joinedAt))
                        .map(RoomPlayerState::userId)
                        .orElseThrow();

                RoomState updated = new RoomState(
                        room.id(), room.roomName(), room.gameType(), room.language(),
                        room.maxPlayers(), nextHost, room.activeGameId(), room.createdAt(), now
                );
                roomStateStore.saveRoom(updated);

                roomStateStore.addHostHistory(new RoomHostHistoryRecord(
                        roomId, userId, nextHost, HostChangeReason.LEAVE, now
                ));

                roomEventPublisher.roomHostChanged(roomId, userId, nextHost, HostChangeReason.LEAVE.name());
            }

            long version = roomStateStore.incrementAndGetListVersion();
            RoomState current = roomStateStore.getRoom(roomId).orElseThrow();

            // 방 구독자에 해당 참가자 퇴장 브로드캐스트
            roomEventPublisher.roomPlayerLeft(roomId, userId);
            // 방 목록 상태 변경 브로드캐스트
            roomEventPublisher.roomListUpsert(RoomSummaryResponse.from(current, remaining.size()), version);

            return buildRoomDetailResponse(roomId);
        });
    }

    @Transactional
    public RoomDetailResponse delegateHost(UUID roomId, UUID requesterId, UUID newHostPlayerId) {
        return lockManager.runWithLock("room:" + roomId, Duration.ofSeconds(5), () -> {
            RoomState room = roomStateStore.getRoom(roomId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.ROOM_NOT_FOUND));

            // 요청자가 방장인지 검증
            if (!room.hostUserId().equals(requesterId)) {
                throw new BusinessException(ErrorCode.NOT_HOST);
            }

            // 위임받을 유저가 해당 방의 참가자가 맞는지 검증
            UUID newHostUserId = roomStateStore.getPlayerByPlayerId(roomId, newHostPlayerId)
                    .map(RoomPlayerState::userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.PLAYER_NOT_IN_ROOM));

            // 방 상태 변경 (방장 변경)
            Instant now = Instant.now();
            RoomState updated = new RoomState(
                    room.id(), room.roomName(), room.gameType(), room.language(),
                    room.maxPlayers(), newHostUserId, room.activeGameId(), room.createdAt(), now
            );
            roomStateStore.saveRoom(updated);

            // 방장 변경 이력 추가
            roomStateStore.addHostHistory(new RoomHostHistoryRecord(roomId, requesterId, newHostUserId, HostChangeReason.MANUAL, now));

            // 방장 변경 상태 브로드캐스트
            roomEventPublisher.roomHostChanged(roomId, requesterId, newHostUserId, HostChangeReason.MANUAL.name());

            return buildRoomDetailResponse(roomId);
        });
    }

    @Transactional
    public RoomDetailResponse kickPlayer(UUID roomId, UUID requesterId, UUID targetPlayerId) {
        return lockManager.runWithLock("room:" + roomId, Duration.ofSeconds(5), () -> {
            RoomState room = roomStateStore.getRoom(roomId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.ROOM_NOT_FOUND));

            // 요청자가 방장인지 검증
            if (!room.hostUserId().equals(requesterId)) {
                throw new BusinessException(ErrorCode.NOT_HOST);
            }

            // 강퇴당할 유저가 해당 방의 참가자가 맞는지 검증
            RoomPlayerState target = roomStateStore.getPlayerByPlayerId(roomId, targetPlayerId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.PLAYER_NOT_IN_ROOM));
            UUID targetUserId = target.userId();

            // 방장 자신을 강퇴하려는 시도인지 검증
            if (requesterId.equals(targetUserId)) {
                throw new BusinessException(ErrorCode.CANNOT_KICK_SELF);
            }

            // 대상 유저 강퇴
            Instant now = Instant.now();
            RoomPlayerState kicked = new RoomPlayerState(
                    target.id(), target.roomId(), target.userId(), target.participantStatus(), target.joinedAt(), now, target.disconnectedAt()
            );
            roomStateStore.savePlayer(kicked);

            // 강퇴 이력 추가
            roomStateStore.addKick(new RoomKickRecord(roomId, targetUserId, requesterId, now));

            long version = roomStateStore.incrementAndGetListVersion();
            long currentPlayers = roomStateStore.getPlayers(roomId).stream()
                    .filter(player -> player.leftAt() == null)
                    .count();

            // 강퇴 이벤트 브로드캐스트
            roomEventPublisher.roomKicked(roomId, targetUserId, requesterId, now);
            roomEventPublisher.roomPlayerLeft(roomId, targetUserId);
            roomEventPublisher.roomListUpsert(RoomSummaryResponse.from(room, currentPlayers), version);

            return buildRoomDetailResponse(roomId);
        });
    }

    @Transactional
    public RoomDetailResponse setReady(UUID roomId, UUID userId, boolean ready) {
        return lockManager.runWithLock("room:" + roomId, Duration.ofSeconds(5), () -> {
            RoomPlayerState current = roomStateStore.getPlayer(roomId, userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.PLAYER_NOT_IN_ROOM));

            // 유저 준비 상태 변경
            ParticipantStatus newStatus = ready ? ParticipantStatus.READY : ParticipantStatus.UNREADY;
            RoomPlayerState updated = new RoomPlayerState(
                    current.id(), current.roomId(), current.userId(), newStatus, current.joinedAt(), current.leftAt(), current.disconnectedAt()
            );
            roomStateStore.savePlayer(updated);

            // 해당 방에 유저 준비 상태 변경 내역 브로드캐스트
            roomEventPublisher.roomPlayerReady(roomId, userId, newStatus);

            return buildRoomDetailResponse(roomId);
        });
    }

    @Transactional
    public UUID startGame(UUID roomId, UUID requesterId) {
        return lockManager.runWithLock("room:" + roomId, Duration.ofSeconds(5), () -> {
            RoomState room = roomStateStore.getRoom(roomId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.ROOM_NOT_FOUND));

            // 방장만 게임 시작 요청 가능
            if (!room.hostUserId().equals(requesterId)) {
                throw new BusinessException(ErrorCode.NOT_HOST);
            }

            // 모든 참가자가 접속 중인지 검증
            List<RoomPlayerState> active = roomStateStore.getPlayers(roomId).stream()
                    .filter(player -> player.leftAt() == null)
                    .toList();

            // 1인 게임 시작 불가
            if (active.size() < 2) {
                throw new BusinessException(ErrorCode.NOT_ENOUGH_PLAYERS);
            }

            // 모든 참가자가 준비 상태인지 검증
            if (!active.stream().allMatch(player -> player.participantStatus() == ParticipantStatus.READY)) {
                throw new BusinessException(ErrorCode.NOT_ALL_READY);
            }

            // 현재 방 상태 최종 저장
            UUID gameId = UUID.randomUUID();
            Instant now = Instant.now();
            RoomState updated = new RoomState(
                    room.id(), room.roomName(), room.gameType(), room.language(),
                    room.maxPlayers(), room.hostUserId(), gameId,
                    room.createdAt(), now
            );
            roomStateStore.saveRoom(updated);
            long version = roomStateStore.incrementAndGetListVersion();

            // Game 상태 초기화
            boolean ranked = GameType.RANKED.name().equals(room.gameType());
            GameType gameType = ranked ? GameType.RANKED : GameType.NORMAL;
            List<GameParticipant> participants = active.stream()
                    .map(player -> new GameParticipant(player.id(), player.userId()))
                    .toList();
            gameService.createGame(gameId, roomId, gameType, participants, null);

            String pageRoute = (ranked ? "/game/ranked/" : "/game/normal/") + gameId;
            roomEventPublisher.roomGameStarted(
                    roomId, gameId, room.gameType(),
                    pageRoute, now, null, 0L);
            roomEventPublisher.roomListUpsert(
                    RoomSummaryResponse.from(updated, active.size()), version);

            return gameId;
        });
    }

    private RoomDetailResponse buildRoomDetailResponse(UUID roomId) {
        RoomState room = roomStateStore.getRoom(roomId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ROOM_NOT_FOUND));

        List<RoomPlayerState> active = roomStateStore.getPlayers(roomId)
                .stream()
                .filter(player -> player.leftAt() == null)
                .toList();

        return RoomDetailResponse.from(room, active);
    }

    private long activePlayerCount(UUID roomId) {
        return roomStateStore.getPlayers(roomId)
                .stream()
                .filter(player -> player.leftAt() == null)
                .count();
    }
}

