package com.lol.beapi.lolbeapi.modules.room.repository;

import com.lol.beapi.lolbeapi.modules.room.domain.RoomHostHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RoomHostHistoryRepository extends JpaRepository<RoomHostHistory, UUID> {
}
