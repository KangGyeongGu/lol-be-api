package com.lol.beapi.lolbeapi.modules.game.repository;

import com.lol.beapi.lolbeapi.modules.game.domain.Game;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface GameRepository extends JpaRepository<Game, UUID> {
}
