package com.lol.beapi.lolbeapi.modules.game.scheduler;

import com.lol.beapi.lolbeapi.common.lock.LockManager;
import com.lol.beapi.lolbeapi.modules.game.event.GameEventPublisher;
import com.lol.beapi.lolbeapi.state.game.dto.ActiveEffectState;
import com.lol.beapi.lolbeapi.state.game.store.EffectStateStore;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class EffectExpirationScheduler {

    private final GameStateStore gameStateStore;
    private final EffectStateStore effectStateStore;
    private final GameEventPublisher gameEventPublisher;
    private final LockManager lockManager;

    @Scheduled(fixedRate = 1000)
    @SchedulerLock(name = "effectExpirationScheduler", lockAtMostFor = "PT30S")
    public void checkExpiredEffects() {
        // (1) 활성 게임 조회
        List<UUID> activeGameIds = gameStateStore.getAllActiveGameIds();
        if (activeGameIds.isEmpty()) {
            return;
        }

        Instant now = Instant.now();
        int[] expiredCount = {0};

        for (UUID gameId : activeGameIds) {
            try {
                lockManager.tryRunWithLock("effect:" + gameId, Duration.ofSeconds(5), () -> {
                    // (2) 해당 게임의 전체 효과 조회 (만료 포함)
                    List<ActiveEffectState> effects = effectStateStore.getAllEffects(gameId);

                    for (ActiveEffectState effect : effects) {
                        // (3) 만료 여부 체크
                        if (!effect.expiresAt().isAfter(now)) {
                            // (4) 만료 시 이벤트 발행
                            gameEventPublisher.effectRemoved(gameId, effect.uniqueId().toString(), effect.userId(), "EXPIRED", now);

                            // (5) 상태 저장소에서 만료된 해당 이펙트 제거
                            effectStateStore.removeEffect(gameId, effect.uniqueId());
                            expiredCount[0]++;
                        }
                    }
                });
            } catch (Exception ex) {
                log.error("Failed to process effect expiration for gameId={}", gameId, ex);
            }
        }

        if (expiredCount[0] > 0) {
            log.info("Expired {} effects across {} active games", expiredCount, activeGameIds.size());
        }
    }
}
