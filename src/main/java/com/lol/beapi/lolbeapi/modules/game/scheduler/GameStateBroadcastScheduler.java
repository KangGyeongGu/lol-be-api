package com.lol.beapi.lolbeapi.modules.game.scheduler;

import com.lol.beapi.lolbeapi.modules.game.event.GameEventPublisher;
import com.lol.beapi.lolbeapi.modules.game.service.GameService;
import com.lol.beapi.lolbeapi.modules.game.service.GameStateCache;
import com.lol.beapi.lolbeapi.modules.game.web.response.GameStateResponse;
import com.lol.beapi.lolbeapi.state.game.dto.GameSnapshot;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class GameStateBroadcastScheduler {

    private final GameStateStore gameStateStore;
    private final GameService gameService;
    private final GameEventPublisher gameEventPublisher;
    private final GameStateCache gameStateCache;

    /**
     * 활성 게임 별 공개된 상태 및 서버 시각 브로드 캐스트
     * */
    @Scheduled(fixedRateString = "${game.state-sync.interval-ms}")
    @SchedulerLock(name = "gameStateBroadcastScheduler", lockAtMostFor = "PT30S")
    public void broadcastActiveGameStates() {
        List<UUID> activeGameIds = gameStateStore.getAllActiveGameIds();
        if (activeGameIds.isEmpty()) return;

        Instant now = Instant.now();
        for (GameSnapshot snapshot : gameStateStore.getGameSnapshots(activeGameIds)) {
            UUID gameId = snapshot.game().id();
            try {
                gameStateCache.put(snapshot);
                GameStateResponse state = gameService.getPublicState(gameId);
                if (state != null) {
                    gameEventPublisher.gameStateSync(gameId, state, now);
                }
            } catch (Exception ex) {
                log.error("Failed to broadcast state for gameId={}", gameId, ex);
            }
        }
    }
}
