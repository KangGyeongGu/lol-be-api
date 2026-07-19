package com.lol.beapi.lolbeapi.modules.room.service;

import com.lol.beapi.lolbeapi.state.room.dto.RoomState;
import com.lol.beapi.lolbeapi.state.room.store.RoomStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RoomListCache {

    private static final long TTL_MS = 1000;
    private final RoomStateStore roomStateStore;
    private volatile Snapshot snapshot;

    public record Snapshot(
            List<RoomState> sortedRooms,
            Map<UUID, Long> activeCounts,
            long listVersion,
            long expiresAt
    ) {
    }

    public Snapshot get() {
        Snapshot current = snapshot;
        if (current != null && System.currentTimeMillis() < current.expiresAt()) {
            return current;
        }
        return reload();
    }

    private synchronized Snapshot reload() {
        Snapshot current = snapshot;
        if (current != null && System.currentTimeMillis() < current.expiresAt()) {
            return current;
        }

        List<RoomState> sorted = roomStateStore.getAllActiveRooms().stream()
                .sorted(Comparator
                        .comparing(RoomState::updatedAt).reversed()
                        .thenComparing(RoomState::id))
                .toList();

        Map<UUID, Long> counts = roomStateStore.getActivePlayerCounts(sorted.stream().map(RoomState::id).toList());

        long version = roomStateStore.getListVersion();
        Snapshot fresh = new Snapshot(sorted, counts, version, System.currentTimeMillis() + TTL_MS);
        snapshot = fresh;
        return fresh;

    }
}
