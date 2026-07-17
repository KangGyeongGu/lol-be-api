package com.lol.beapi.lolbeapi.modules.room.scheduler;

import com.lol.beapi.lolbeapi.modules.room.config.RoomCleanupProperties;
import com.lol.beapi.lolbeapi.modules.room.service.RoomPresenceService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class RoomCleanupScheduler {

    private final RoomPresenceService roomPresenceService;
    private final RoomCleanupProperties roomCleanupProperties;

    /**
     * 연결 유실 후 타임 아웃된 참가자를 주기적으로 제거
     * */
    @Scheduled(fixedRateString = "${room.cleanup.interval-ms}")
    @SchedulerLock(name = "roomCleanupScheduler", lockAtMostFor = "PT30S")
    public void cleanup() {
        roomPresenceService.cleanupDisconnected(
                Duration.ofSeconds(roomCleanupProperties.disconnectTimeoutSec()));
    }
}
