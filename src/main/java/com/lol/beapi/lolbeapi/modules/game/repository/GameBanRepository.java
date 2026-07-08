package com.lol.beapi.lolbeapi.modules.game.repository;

import com.lol.beapi.lolbeapi.modules.game.domain.GameBan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface GameBanRepository extends JpaRepository<GameBan, UUID> {
}
