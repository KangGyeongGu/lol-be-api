package com.lol.beapi.lolbeapi.modules.game.service;

import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import com.lol.beapi.lolbeapi.common.lock.LockManager;
import com.lol.beapi.lolbeapi.modules.catalog.domain.Algorithm;
import com.lol.beapi.lolbeapi.modules.catalog.repository.AlgorithmRepository;
import com.lol.beapi.lolbeapi.modules.game.config.GameStageProperties;
import com.lol.beapi.lolbeapi.modules.game.domain.GameStage;
import com.lol.beapi.lolbeapi.modules.game.domain.GameStageMachine;
import com.lol.beapi.lolbeapi.modules.game.domain.GameType;
import com.lol.beapi.lolbeapi.modules.game.event.GameEventData;
import com.lol.beapi.lolbeapi.modules.game.repository.GameRepository;
import com.lol.beapi.lolbeapi.modules.game.web.response.GameStateResponse;
import com.lol.beapi.lolbeapi.modules.game.web.response.InventoryResponse;
import com.lol.beapi.lolbeapi.modules.room.event.RoomEventPublisher;
import com.lol.beapi.lolbeapi.modules.user.domain.User;
import com.lol.beapi.lolbeapi.modules.user.repository.UserRepository;
import com.lol.beapi.lolbeapi.state.game.dto.GamePlayerState;
import com.lol.beapi.lolbeapi.state.game.dto.GameSnapshot;
import com.lol.beapi.lolbeapi.state.game.dto.GameState;
import com.lol.beapi.lolbeapi.state.game.store.BanPickStateStore;
import com.lol.beapi.lolbeapi.state.game.store.EffectStateStore;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import com.lol.beapi.lolbeapi.state.game.store.ShopStateStore;
import com.lol.beapi.lolbeapi.state.room.store.RoomStateStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Service
@RequiredArgsConstructor
public class GameService {

    private final GameStateStore gameStateStore;
    private final GameStageProperties stageProperties;
    private final ShopStateStore shopStateStore;
    private final RoomStateStore roomStateStore;
    private final BanPickStateStore banPickStateStore;
    private final EffectStateStore effectStateStore;
    private final GameRepository gameRepository;
    private final UserRepository userRepository;
    private final AlgorithmRepository algorithmRepository;
    private final GameCheckpointService gameCheckpointService;
    private final GameSnapshotWriter gameSnapshotWriter;
    private final GameResultService gameResultService;
    private final GameInventoryService gameInventoryService;
    private final RoomEventPublisher roomEventPublisher;
    private final LockManager lockManager;
    private final GameStateCache gameStateCache;

    @Transactional
    public GameState createGame(UUID gameId, UUID roomId, GameType gameType, List<GameParticipant> participants, List<Integer> scoresBefore) {
        Instant now = Instant.now();

        // 게임 생성 및 저장
        GameState game = new GameState(
                gameId, roomId, gameType.name(), GameStage.LOBBY.name(),
                now, null,
                now, null,
                null, null,
                now
        );
        gameStateStore.saveGame(game);

        for (int i = 0; i < participants.size(); i++) {
            GameParticipant participant = participants.get(i);
            UUID userId = participant.userId();
            int scoreBefore = (scoresBefore != null && i < scoresBefore.size()) ? scoresBefore.get(i) : 0;
            int coinBefore = userRepository.findById(userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN))
                    .getCoin();
            GamePlayerState player = new GamePlayerState(
                    UUID.randomUUID(), participant.playerId(), gameId, userId,
                    "CONNECTED", scoreBefore, coinBefore, null, null, null
            );
            gameStateStore.saveGamePlayer(player);
        }

        gameCheckpointService.persistGameSkeleton(game);

        log.info("Game initialized in LOBBY: gameId={}, roomId={}, type={}, players={}", gameId, roomId, gameType, participants.size());

        return game;
    }

    @Transactional
    public void transitionStage(UUID gameId, GameStage nextStage) {
        GameState game = gameStateStore.getGame(gameId)
                .orElseThrow(() -> new BusinessException(ErrorCode.GAME_NOT_FOUND));

        GameStage currentStage = GameStage.valueOf(game.stage());
        GameType gameType = GameType.valueOf(game.gameType());

        validateStageTransition(currentStage, gameType, nextStage);

        Instant stageStartedAt = Instant.now();
        Instant stageDeadlineAt = calculateStageDeadline(nextStage, stageStartedAt);

        UUID finalPickedAlgorithmId = game.finalPickedAlgorithmId();
        if (nextStage == GameStage.PLAY && finalPickedAlgorithmId == null) {
            finalPickedAlgorithmId = pickRandomActiveAlgorithmId();
        }

        GameState updated = new GameState(
                game.id(), game.roomId(), game.gameType(), nextStage.name(),
                stageStartedAt, stageDeadlineAt,
                game.startedAt(), game.finishedAt(),
                game.finalBannedAlgorithmId(), finalPickedAlgorithmId,
                game.createdAt()
        );

        if (nextStage == GameStage.PLAY) {
            gameCheckpointService.persistOnPlayEntry(updated);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    gameStateStore.saveGame(updated);
                }
            });
        } else {
            gameStateStore.saveGame(updated);
        }
    }

    /**
     * 현재 게임 상태 조회
     * */
    @Transactional(readOnly = true)
    public GameStateResponse getGameState(UUID gameId, UUID userId) {
        GameSnapshot snapshot = gameStateCache.get(gameId)
                .orElseThrow(() -> new BusinessException(ErrorCode.GAME_NOT_FOUND));

        boolean participant = snapshot.players().stream()
                        .anyMatch(p -> p.userId().equals(userId));

        if (!participant) {
            throw new BusinessException(ErrorCode.NOT_GAME_PARTICIPANT);
        }
        return toResponse(snapshot);
    }

    /**
     * 공개 게임 상태 조회 (브로드캐스트 전용, 개인정보 제외)
     * */
    @Transactional(readOnly = true)
    public GameStateResponse getPublicState(UUID gameId) {
        return gameStateCache.get(gameId)
                .map(this::toResponse)
                .orElse(null);
    }

    /**
     * 게임 상태 조회 (특정 유저 전용, 개인정보 포함)
     * */
    @Transactional(readOnly = true)
    public GameStateResponse getPersonalizedState(UUID gameId, UUID userId) {
        GameState game = gameStateStore.getGame(gameId)
                .orElseThrow(() -> new BusinessException(ErrorCode.GAME_NOT_FOUND));

        gameStateStore.getGamePlayer(gameId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_GAME_PARTICIPANT));

        int coin = gameInventoryService.calculateCoin(gameId, userId);
        InventoryResponse inventory = gameInventoryService.calculateInventory(gameId, userId);

        return GameStateResponse.of(
                game, gameStateStore.getGamePlayers(game.id()), coin, inventory
        );
    }

    @Transactional
    public List<GameEventData.GameFinishedResult> finishGame(UUID gameId) {
        GameState game = gameStateStore.getGame(gameId)
                .orElseThrow(() -> new BusinessException(ErrorCode.GAME_NOT_FOUND));

        if (game.stage().equals(GameStage.FINISHED.name())) {
            throw new BusinessException(ErrorCode.GAME_ALREADY_FINISHED);
        }

        Instant finishedAt = Instant.now();

        // 정산 진입 가드
        if (gameRepository.markFinishedIfNotYet(gameId, GameStage.FINISHED, finishedAt) == 0) {
            throw new BusinessException(ErrorCode.GAME_ALREADY_FINISHED);
        }

        // 사용기록 최종 Write-Back
        gameSnapshotWriter.flushUsages(gameId);

        // 게임 종료 결과 정산
        List<GameEventData.GameFinishedResult> results = gameResultService.computeResults(game);

        for (GamePlayerState player : gameStateStore.getGamePlayers(gameId)) {
            userRepository.findById(player.userId()).ifPresent(User::leaveGame);
        }

        // 방의 게임 진행 중 표시 해제
        lockManager.runWithLock("room:" + game.roomId(), Duration.ofSeconds(5), () -> {
            roomStateStore.getRoom(game.roomId()).ifPresent(room -> {
                roomStateStore.deleteRoom(game.roomId());
                long version = roomStateStore.incrementAndGetListVersion();
                roomEventPublisher.roomListRemoved(game.roomId(), version, "GAME_FINISHED");
            });
        });

        // 게임 및 연관 상태 정보 제거
        gameStateStore.deleteGame(gameId);
        gameStateCache.evict(gameId);
        shopStateStore.clear(gameId);
        banPickStateStore.clear(gameId);
        effectStateStore.clear(gameId);

        return results;
    }

    private UUID pickRandomActiveAlgorithmId() {
        List<Algorithm> active = algorithmRepository.findByIsActiveTrue();
        if (active.isEmpty()) {
            return null;
        }
        return active.get(ThreadLocalRandom.current().nextInt(active.size())).getId();
    }

    private void validateStageTransition(GameStage currentStage, GameType gameType, GameStage nextStage) {
        GameStage allowedNextStage = GameStageMachine.nextStage(gameType, currentStage);
        if (allowedNextStage != null && nextStage != allowedNextStage) {
            throw new BusinessException(ErrorCode.INVALID_STAGE_ACTION);
        }
        if (currentStage == GameStage.FINISHED) {
            throw new BusinessException(ErrorCode.GAME_ALREADY_FINISHED);
        }
    }

    private Instant calculateStageDeadline(GameStage stage, Instant startedAt) {
        long durationSeconds = switch (stage) {
            case BAN -> stageProperties.ban();
            case PICK -> stageProperties.pick();
            case SHOP -> stageProperties.shop();
            case PLAY -> stageProperties.play();
            default -> 0;
        };
        return durationSeconds > 0 ? startedAt.plusSeconds(durationSeconds) : null;
    }

    private GameStateResponse toResponse(GameSnapshot snapshot) {
        return GameStateResponse.of(
                snapshot.game(), snapshot.players(), 0, InventoryResponse.empty()
        );
    }

}
