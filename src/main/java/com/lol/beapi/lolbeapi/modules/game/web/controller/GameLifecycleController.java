package com.lol.beapi.lolbeapi.modules.game.web.controller;

import com.lol.beapi.lolbeapi.common.dto.ApiResponse;
import com.lol.beapi.lolbeapi.common.util.RequestContextHolder;
import com.lol.beapi.lolbeapi.common.util.SecurityUtil;
import com.lol.beapi.lolbeapi.modules.game.service.GameBanPickService;
import com.lol.beapi.lolbeapi.modules.game.service.GameEffectService;
import com.lol.beapi.lolbeapi.modules.game.service.GameService;
import com.lol.beapi.lolbeapi.modules.game.service.GameShopService;
import com.lol.beapi.lolbeapi.modules.game.web.request.BanPickRequest;
import com.lol.beapi.lolbeapi.modules.game.web.request.ShopPurchaseRequest;
import com.lol.beapi.lolbeapi.modules.game.web.request.UseItemRequest;
import com.lol.beapi.lolbeapi.modules.game.web.request.UseSpellRequest;
import com.lol.beapi.lolbeapi.modules.game.web.response.GameStateResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/games")
@RequiredArgsConstructor
public class GameLifecycleController {

    private final GameService gameService;
    private final GameBanPickService gameBanPickService;
    private final GameShopService gameShopService;
    private final GameEffectService gameEffectService;

    @GetMapping("/{gameId}")
    public ApiResponse<GameStateResponse> getGameState(@PathVariable UUID gameId) {
        UUID userId = UUID.fromString(SecurityUtil.getCurrentUserId());
        GameStateResponse response = gameService.getGameState(gameId, userId);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

    @PostMapping("/{gameId}/ban")
    public ApiResponse<GameStateResponse> submitBan(
            @PathVariable UUID gameId,
            @Valid @RequestBody BanPickRequest request
            ) {
        UUID userId = UUID.fromString(SecurityUtil.getCurrentUserId());
        GameStateResponse response = gameBanPickService.submitBan(gameId, userId, request);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

    @PostMapping("/{gameId}/pick")
    public ApiResponse<GameStateResponse> submitPick(
            @PathVariable UUID gameId,
            @Valid @RequestBody BanPickRequest request
            ) {
        UUID userId = UUID.fromString(SecurityUtil.getCurrentUserId());
        GameStateResponse response = gameBanPickService.submitPick(gameId, userId, request);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

    @PostMapping("/{gameId}/shop/purchase")
    public ApiResponse<GameStateResponse> purchaseShop(
            @PathVariable UUID gameId,
            @Valid @RequestBody ShopPurchaseRequest request
            ) {
        UUID userId = UUID.fromString(SecurityUtil.getCurrentUserId());
        GameStateResponse response = gameShopService.purchaseShop(gameId, userId, request);
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

    @PostMapping("/{gameId}/use-item")
    public ApiResponse<GameStateResponse> useItem(
            @PathVariable UUID gameId,
            @Valid @RequestBody UseItemRequest request
            ) {
        UUID userId = UUID.fromString(SecurityUtil.getCurrentUserId());
        GameStateResponse response = gameEffectService.useItem(
                gameId, userId, UUID.fromString(request.itemId()), UUID.fromString(request.targetPlayerId()));
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }

    @PostMapping("/{gameId}/use-spell")
    public ApiResponse<GameStateResponse> useSpell(
            @PathVariable UUID gameId,
            @RequestBody UseSpellRequest request
    ) {
        UUID userId = UUID.fromString(SecurityUtil.getCurrentUserId());
        GameStateResponse response = gameEffectService.useSpell(
                gameId, userId, UUID.fromString(request.spellId()));
        return ApiResponse.success(response, RequestContextHolder.getRequestId());
    }
}
