package com.lol.beapi.lolbeapi.modules.room.repository;

import com.lol.beapi.lolbeapi.modules.room.domain.RoomPlayer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RoomPlayerRepository extends JpaRepository<RoomPlayer, UUID> {
}
