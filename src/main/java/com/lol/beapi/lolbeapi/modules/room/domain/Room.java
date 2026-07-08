package com.lol.beapi.lolbeapi.modules.room.domain;

import com.lol.beapi.lolbeapi.common.domain.BaseTimeEntity;
import com.lol.beapi.lolbeapi.modules.game.domain.GameType;
import com.lol.beapi.lolbeapi.modules.user.domain.Language;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "room")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Room {

    @Id
    private UUID id;

    @Column(name = "room_name", nullable = false)
    private String roomName;

    @Enumerated(EnumType.STRING)
    @Column(name = "game_type", nullable = false)
    private GameType gameType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Language language;

    @Column(name = "max_players", nullable = false)
    private int maxPlayers;

    @Column(name = "host_user_id", nullable = false)
    private UUID hostUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Builder(access = AccessLevel.PRIVATE)
    private Room(UUID id, String roomName, GameType gameType, Language language, int maxPlayers, UUID hostUserId, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.roomName = roomName;
        this.gameType = gameType;
        this.language = language;
        this.maxPlayers = maxPlayers;
        this.hostUserId = hostUserId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Room of(UUID id, String roomName, GameType gameType, Language language, int maxPlayers, UUID hostUserId, Instant createdAt, Instant updatedAt) {
        return Room.builder()
                .id(id)
                .roomName(roomName)
                .gameType(gameType)
                .language(language)
                .maxPlayers(maxPlayers)
                .hostUserId(hostUserId)
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .build();
    }
}
