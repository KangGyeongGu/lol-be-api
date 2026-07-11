package com.lol.beapi.lolbeapi.modules.room.service;

import com.lol.beapi.lolbeapi.modules.room.util.CursorUtils;
import com.lol.beapi.lolbeapi.modules.room.web.response.RoomListResponse;
import com.lol.beapi.lolbeapi.modules.room.web.response.RoomSummaryResponse;
import com.lol.beapi.lolbeapi.state.room.dto.RoomState;
import com.lol.beapi.lolbeapi.state.room.store.RoomStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class RoomQueryService {

    private final RoomStateStore roomStateStore;

    public RoomListResponse listRooms(String cursor, int size) {
        List<RoomState> all = roomStateStore.getAllActiveRooms();

        Stream<RoomState> sorted = all.stream()
                .sorted(Comparator
                        .comparing(RoomState::updatedAt).reversed()
                        .thenComparing(RoomState::id));

        if (cursor != null) {
            CursorUtils.Decoded decodedCursor = CursorUtils.decode(cursor);
            sorted = sorted.filter(room ->
                    room.updatedAt().isBefore(decodedCursor.updatedAt()) ||
                            (room.updatedAt().equals(decodedCursor.updatedAt()) &&
                                    room.id().compareTo(decodedCursor.roomId()) > 0));
        }

        List<RoomState> page = sorted.limit(size + 1).toList();
        boolean hasNext = page.size() > size;
        List<RoomState> visible = hasNext ? page.subList(0, size) : page;

        String nextCursor = null;
        if (hasNext) {
            RoomState last = visible.get(visible.size() - 1);
            nextCursor = CursorUtils.encode(last.updatedAt(), last.id());
        }

        long currentVersion = roomStateStore.getListVersion();
        List<RoomSummaryResponse> summaries = visible.stream()
                .map(room -> RoomSummaryResponse.from(
                        room,
                        roomStateStore.getPlayers(room.id()).stream()
                                .filter(player -> player.leftAt() == null).count()))
                .toList();

        return new RoomListResponse(summaries, nextCursor, currentVersion);
    }
}
