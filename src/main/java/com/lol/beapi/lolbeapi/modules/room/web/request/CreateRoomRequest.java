package com.lol.beapi.lolbeapi.modules.room.web.request;

import com.lol.beapi.lolbeapi.state.room.dto.RoomState;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateRoomRequest(
        @NotBlank @Size(max=30) String roomName,
        @NotBlank String gameType,
        @NotBlank String language,
        @Min(2) @Max(6) int maxPlayers
) {
    public RoomState toStateDto(UUID hostUserId) {
        return RoomState.create(
                hostUserId,
                roomName,
                gameType,
                language(),
                maxPlayers
        );
    }
}
