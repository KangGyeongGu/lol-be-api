package com.lol.beapi.lolbeapi.modules.room.event;

import com.lol.beapi.lolbeapi.common.event.EventPublisher;
import com.lol.beapi.lolbeapi.common.event.EventType;
import com.lol.beapi.lolbeapi.modules.room.web.response.RoomSummaryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import static com.lol.beapi.lolbeapi.modules.room.event.RoomEventData.*;

@Component
@RequiredArgsConstructor
public class RoomListEventBuffer {

    private static final String TOPIC_ROOM_LIST = "/topic/rooms/list";
    private static final long FLUSH_INTERVAL_MS = 200;

    private final ConcurrentHashMap<UUID, Object> pending = new ConcurrentHashMap<>();
    private final AtomicLong maxVersion = new AtomicLong();

    private final EventPublisher eventPublisher;

    public void upsert(RoomSummaryResponse room, long listVersion) {
        pending.put(room.roomId(), room);
        maxVersion.accumulateAndGet(listVersion, Math::max);
    }

    public void removed(UUID roomId, long listVersion, String reason) {
        pending.put(roomId, new RemovedRoom(roomId.toString(), reason));
        maxVersion.accumulateAndGet(listVersion, Math::max);
    }

    @Scheduled(fixedDelay = FLUSH_INTERVAL_MS)
    public void flush() {
        if (pending.isEmpty()) return;

        List<RoomSummaryResponse> upserts = new ArrayList<>();
        List<RemovedRoom> removed = new ArrayList<>();
        for (UUID roomId : List.copyOf(pending.keySet())) {
            Object change = pending.remove(roomId);

            if (change instanceof RoomSummaryResponse summary) {
                upserts.add(summary);
            } else if (change instanceof RemovedRoom removedRoom) {
                removed.add(removedRoom);
            }
        }

        if (upserts.isEmpty() && removed.isEmpty()) return;

        eventPublisher.broadcast(TOPIC_ROOM_LIST, EventType.ROOM_LIST_CHANGED, new RoomListChangedEventData(upserts, removed, maxVersion.get()));
    }


}
