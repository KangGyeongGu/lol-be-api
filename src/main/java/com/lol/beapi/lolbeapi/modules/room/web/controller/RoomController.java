package com.lol.beapi.lolbeapi.modules.room.web.controller;

import com.lol.beapi.lolbeapi.common.dto.ApiResponse;
import com.lol.beapi.lolbeapi.common.util.RequestContextHolder;
import com.lol.beapi.lolbeapi.common.util.SecurityUtil;
import com.lol.beapi.lolbeapi.modules.room.service.RoomQueryService;
import com.lol.beapi.lolbeapi.modules.room.service.RoomService;
import com.lol.beapi.lolbeapi.modules.room.web.request.CreateRoomRequest;
import com.lol.beapi.lolbeapi.modules.room.web.response.RoomDetailResponse;
import com.lol.beapi.lolbeapi.modules.room.web.response.RoomListResponse;
import jakarta.annotation.Nullable;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/rooms")
@RequiredArgsConstructor
public class RoomController {

    private final RoomService roomService;
    private final RoomQueryService roomQueryService;

    @PostMapping
    public ApiResponse<RoomDetailResponse> createRoom(@Valid @RequestBody CreateRoomRequest request) {
        UUID userId = UUID.fromString(SecurityUtil.getCurrentUserId());
        RoomDetailResponse response = roomService.createRoom(userId, request);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

    @PostMapping("/{roomId}/join")
    public ApiResponse<RoomDetailResponse> joinRoom(@PathVariable UUID roomId) {
        UUID userId = UUID.fromString(SecurityUtil.getCurrentUserId());
        RoomDetailResponse response = roomService.joinRoom(roomId, userId);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

    @PostMapping("/{roomId}/leave")
    public ApiResponse<RoomDetailResponse> leaveRoom(@PathVariable UUID roomId) {
        UUID userId = UUID.fromString(SecurityUtil.getCurrentUserId());
        RoomDetailResponse response = roomService.leaveRoom(roomId, userId);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

    @GetMapping
    public ApiResponse<RoomListResponse> listRooms(
            @RequestParam(required = false) @Nullable String cursor,
            @RequestParam(defaultValue = "20") int size
    ) {
        RoomListResponse response = roomQueryService.listRooms(cursor, size);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

    @PostMapping("/{roomId}/delegate/{newHostPlayerId}")
    public ApiResponse<RoomDetailResponse> delegateHost(
            @PathVariable UUID roomId,
            @PathVariable UUID newHostPlayerId
    ) {
        UUID userId = UUID.fromString(SecurityUtil.getCurrentUserId());
        RoomDetailResponse response = roomService.delegateHost(roomId, userId, newHostPlayerId);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

    @PostMapping("/{roomId}/kick/{targetPlayerId}")
    public ApiResponse<RoomDetailResponse> kickPlayer(
            @PathVariable UUID roomId,
            @PathVariable UUID targetPlayerId
    ) {
        UUID userId = UUID.fromString(SecurityUtil.getCurrentUserId());
        RoomDetailResponse response = roomService.kickPlayer(roomId, userId, targetPlayerId);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

    @PostMapping("/{roomId}/ready")
    public ApiResponse<RoomDetailResponse> setReady(
            @PathVariable UUID roomId,
            @RequestParam boolean ready
    ) {
        UUID userId = UUID.fromString(SecurityUtil.getCurrentUserId());
        RoomDetailResponse response = roomService.setReady(roomId, userId, ready);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

//    @PostMapping("/{roomId}/start")
//    public ApiResponse<UUID> startGame(@PathVariable UUID roomId) {
//        UUID userId = UUID.fromString(SecurityUtil.getCurrentUserId());
//        RoomDetailResponse response = roomService.startGame(roomId, userId);
//        return ApiResponse.success(response, RequestContextHolder.getRequestId());
//    }
}
