package com.lol.beapi.lolbeapi.state.game.store;

import com.lol.beapi.lolbeapi.state.game.dto.ActiveEffectState;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EffectStateStore {

    void saveEffect(ActiveEffectState effect, Duration ttl);

    List<ActiveEffectState> getActiveEffects(UUID gameId);

    List<ActiveEffectState> getActiveEffectsForUser(UUID gameId, UUID userId);

    Optional<ActiveEffectState> getActiveShield(UUID gameId, UUID userId);

    List<ActiveEffectState> getActiveItemEffectsForUser(UUID gameId, UUID userId);

    List<ActiveEffectState> getAllEffects(UUID gameId);

    void removeEffect(UUID gameId, UUID uniqueId);

    void clear(UUID gameId);
}
