package com.lol.beapi.lolbeapi.state.game.store;

import com.lol.beapi.lolbeapi.state.game.dto.GameBanRecord;
import com.lol.beapi.lolbeapi.state.game.dto.GamePickRecord;

import java.util.List;
import java.util.UUID;

public interface BanPickStateStore {

    boolean markBanSubmitted(UUID gameId, UUID userId);

    boolean markPickSubmitted(UUID gameId, UUID userId);

    void saveBan(GameBanRecord ban);

    List<GameBanRecord> getBans(UUID gameId);

    void savePick(GamePickRecord pick);

    List<GamePickRecord> getPicks(UUID gameId);

    void clear(UUID gameId);
}
