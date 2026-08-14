package com.lol.beapi.lolbeapi.state.room.index;

import java.util.List;
import java.util.UUID;

public interface RoomListChangeIndex {

    record DirtyRoom(UUID roomId, long version) {}

    void markDirty(UUID roomId, long version);

    List<DirtyRoom> getDirtySince(long lastVersion);

    void trimBelow(long minVersion);
}
