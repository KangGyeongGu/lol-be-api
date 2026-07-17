package com.lol.beapi.lolbeapi.modules.game.scheduler;

import com.lol.beapi.lolbeapi.modules.game.domain.GameStage;
import com.lol.beapi.lolbeapi.modules.game.domain.GameStageMachine;
import com.lol.beapi.lolbeapi.modules.game.domain.GameType;
import com.lol.beapi.lolbeapi.modules.game.event.GameEventData;
import com.lol.beapi.lolbeapi.modules.game.event.GameEventPublisher;
import com.lol.beapi.lolbeapi.modules.game.service.GameService;
import com.lol.beapi.lolbeapi.state.game.dto.GameBanRecord;
import com.lol.beapi.lolbeapi.state.game.dto.GamePickRecord;
import com.lol.beapi.lolbeapi.state.game.dto.GameState;
import com.lol.beapi.lolbeapi.state.game.store.BanPickStateStore;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

@Slf4j
@Component
@RequiredArgsConstructor
public class GameStageScheduler {

    private final GameStateStore gameStateStore;
    private final GameService gameService;
    private final GameEventPublisher gameEventPublisher;
    private final BanPickStateStore banPickStateStore;

    @Scheduled(fixedRate = 1000)
    @SchedulerLock(name = "gameStageScheduler", lockAtMostFor = "PT30S")
    public void checkStageTransitions() {

        // (1) 상태저장소에서 활성 게임 ID 조회
        List<UUID> activeGameIds = gameStateStore.getAllActiveGameIds();
        if (activeGameIds.isEmpty()) {
            return;
        }

        Instant now = Instant.now();
        int transitionCount = 0;

        for (UUID gameId : activeGameIds) {
            try {
                // 2. 게임 상태 조회
                GameState game = gameStateStore.getGame(gameId).orElse(null);
                if (game == null) continue;

                GameStage currentStage = GameStage.valueOf(game.stage());
                GameType gameType = GameType.valueOf(game.gameType());

                // 3. FINISHED 게임은 스킵
                if (currentStage == GameStage.FINISHED) continue;

                // 4. LOBBY 상태: 즉시 첫 stage로 전이
                if (currentStage == GameStage.LOBBY) {
                    GameStage firstStage = GameStageMachine.nextStage(gameType, GameStage.LOBBY);
                    gameService.transitionStage(gameId, firstStage);
                    transitionCount++;
                    publishGameStageChangedEvent(gameId);
                    continue;
                }

                // 5. deadline 체크
                if (game.stageDeadlineAt() != null) {
                    boolean deadlineReached = !game.stageDeadlineAt().isAfter(now);

                    if (deadlineReached) {
                        if (currentStage == GameStage.PLAY) {
                            publishGameStageChangedEventForFinished(gameId);
                            List<GameEventData.GameFinishedResult> results =
                                    gameService.finishGame(gameId);
                            gameEventPublisher.gameFinished(
                                    game.id(), game.roomId(),
                                    Instant.now(), results);
                        } else {
                            if (currentStage == GameStage.BAN) {
                                finalizeBan(gameId);
                            } else if (currentStage == GameStage.PICK) {
                                finalizePick(gameId);
                            }

                            GameStage nextStage = GameStageMachine.nextStage(gameType, currentStage);
                            if (nextStage != null) {
                                gameService.transitionStage(gameId, nextStage);
                                transitionCount++;
                                publishGameStageChangedEvent(gameId);
                            }
                        }
                    }
                }
            } catch (Exception e) {
                // 예외 격리 — 한 게임의 실패가 다른 게임 처리에 전파되지 않도록 게임 단위로 격리합니다.
                log.error("Failed to process stage transition for gameId={}", gameId, e);
            }
        }

        if (transitionCount > 0) {
            log.info("Completed {} stage transitions across {} active games",
                    transitionCount, activeGameIds.size());
        }
    }

    private void finalizeBan(UUID gameId) {
        GameState game = gameStateStore.getGame(gameId).orElse(null);
        if (game == null) return;

        List<GameBanRecord> bans = banPickStateStore.getBans(gameId);
        if (bans.isEmpty()) {
            log.info("No bans submitted, skipping GAME_BAN_RINALIZED event: gameId={}", gameId);
            return;
        }

        Map<UUID, VoteTally> banTallies = tally(bans, GameBanRecord::algorithmId);

        UUID finalBannedAlgorithmId = selectWinner(banTallies);
        if (finalBannedAlgorithmId == null) return;

        GameState updated = new GameState(
                game.id(), game.roomId(), game.gameType(), game.stage(),
                game.stageStartedAt(), game.stageDeadlineAt(),
                game.startedAt(), game.finishedAt(),
                finalBannedAlgorithmId, game.finalPickedAlgorithmId(),
                game.createdAt());
        gameStateStore.saveGame(updated);

        gameEventPublisher.gameBanFinalized(game.id(), game.roomId(), finalBannedAlgorithmId, Instant.now());
    }

    private void finalizePick(UUID gameId) {
        GameState game = gameStateStore.getGame(gameId).orElse(null);
        if (game == null) return;

        List<GamePickRecord> picks = banPickStateStore.getPicks(gameId);
        if (picks.isEmpty()) {
            log.info("No picks submitted, skipping GAME_PICK_FINALIZED event: gameId={}", gameId);
            return;
        }

        Map<UUID, VoteTally> pickTallies = tally(picks, GamePickRecord::algorithmId);

        UUID finalPickedAlgorithmId = selectWinner(pickTallies);
        if (finalPickedAlgorithmId == null) return;

        GameState updated = new GameState(
                game.id(), game.roomId(), game.gameType(), game.stage(),
                game.stageStartedAt(), game.stageDeadlineAt(),
                game.startedAt(), game.finishedAt(),
                game.finalBannedAlgorithmId(), finalPickedAlgorithmId,
                game.createdAt());
        gameStateStore.saveGame(updated);

        gameEventPublisher.gamePickFinalized(game.id(), game.roomId(), finalPickedAlgorithmId, Instant.now());
    }

    private record VoteTally(UUID algorithmId, int votes) {
    }

    /**
     * algorithmId 단위로 제출 목록 집계
     * 각 algorithmID에 대해 득표수 조회
     * */
    private <T> Map<UUID, VoteTally> tally(
            List<T> submissions,
            Function<T, UUID> algorithmIdOf
    ) {
        Map<UUID, VoteTally> tallies = new LinkedHashMap<>();
        for (T submission : submissions) {
            UUID algorithmId = algorithmIdOf.apply(submission);
            tallies.merge(
                    algorithmId,
                    new VoteTally(algorithmId, 1),
                    (existing, incoming) -> new VoteTally(
                            algorithmId, existing.votes() + incoming.votes()));
        }
        return tallies;
    }

    private UUID selectWinner(Map<UUID, VoteTally> tallies) {
        int totalVotes = tallies.values().stream().mapToInt(VoteTally::votes).sum();
        if (totalVotes == 0) {
            return null;
        }

        int target = ThreadLocalRandom.current().nextInt(totalVotes);
        int cumulative = 0;
        for (VoteTally tally : tallies.values()) {
            cumulative += tally.votes();
            if (target < cumulative) {
                return tally.algorithmId();
            }
        }

        return null;
    }

    private void publishGameStageChangedEvent(UUID gameId) {
        GameState game = gameStateStore.getGame(gameId).orElse(null);
        if (game == null) return;

        Instant now = Instant.now();
        long remainingMs = game.calculateRemainingMs();
        gameEventPublisher.gameStageChanged(
                game.id(), game.roomId(), game.gameType(), game.stage(),
                game.stageStartedAt(), game.stageDeadlineAt(), remainingMs, now);
    }

    private void publishGameStageChangedEventForFinished(UUID gameId) {
        GameState game = gameStateStore.getGame(gameId).orElse(null);
        if (game == null) return;

        Instant now = Instant.now();
        gameEventPublisher.gameStageChanged(
                game.id(), game.roomId(), game.gameType(), GameStage.FINISHED.name(),
                now, null, 0L, now);
    }
}




