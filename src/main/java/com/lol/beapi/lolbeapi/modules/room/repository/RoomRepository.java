package com.lol.beapi.lolbeapi.modules.room.repository;

import com.lol.beapi.lolbeapi.modules.room.domain.Room;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RoomRepository extends JpaRepository<Room, UUID> {
}
