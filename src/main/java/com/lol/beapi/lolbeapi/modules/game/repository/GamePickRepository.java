package com.lol.beapi.lolbeapi.modules.game.repository;

import com.lol.beapi.lolbeapi.modules.game.domain.GamePick;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface GamePickRepository extends JpaRepository<GamePick, UUID> {
}
