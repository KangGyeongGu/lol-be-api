package com.lol.beapi.lolbeapi.modules.game.service;

import com.lol.beapi.lolbeapi.modules.catalog.repository.AlgorithmRepository;
import com.lol.beapi.lolbeapi.modules.game.event.GameEventPublisher;
import com.lol.beapi.lolbeapi.state.game.store.BanPickStateStore;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class GameBanPickService {

    private final GameStateStore gameStateStore;
    private final AlgorithmRepository algorithmRepository;
    private final BanPickStateStore banPickStateStore;
    private final GameInventoryService gameInventoryService;
    private final GameEventPublisher gameEventPublisher;
}
