package com.lol.beapi.lolbeapi.modules.room.repository;

import com.lol.beapi.lolbeapi.modules.room.domain.RoomKick;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RoomKickRepository extends JpaRepository<RoomKick, UUID> {
}
