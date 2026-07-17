package com.lol.beapi.lolbeapi.modules.game.scheduler;

import com.lol.beapi.lolbeapi.modules.game.domain.GameStage;
import com.lol.beapi.lolbeapi.modules.game.service.GameSnapshotWriter;
import com.lol.beapi.lolbeapi.state.game.dto.GameState;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class GameSnapshotScheduler {

    private final GameStateStore gameStateStore;
    private final GameSnapshotWriter gameSnapshotWriter;

    @Scheduled(fixedRateString = "${game.snapshot.interval-ms}")
    @SchedulerLock(name = "gameSnapshotScheduler", lockAtMostFor = "PT30S")
    public void snapshotActiveGame() {
        List<UUID> activeGameIds = gameStateStore.getAllActiveGameIds();
        if (activeGameIds.isEmpty()) {
            return;
        }

        int snapshotted = 0;
        for (UUID gameId : activeGameIds) {
            try {
                GameState game = gameStateStore.getGame(gameId).orElse(null);
                if (game == null) {
                    continue;
                }

                if (!GameStage.PLAY.name().equals(game.stage())) {
                    continue;
                }

                gameSnapshotWriter.flushUsages(gameId);
                snapshotted++;
            } catch (Exception ex) {
                log.error("Failed to snapshot gameId={}", gameId, ex);
            }
        }

        if (snapshotted > 0) {
            log.debug("Periodic snapshot: flushed usages for {} PLAY games", snapshotted);
        }
    }

}
