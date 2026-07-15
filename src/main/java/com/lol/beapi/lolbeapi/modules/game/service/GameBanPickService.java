package com.lol.beapi.lolbeapi.modules.game.service;

import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import com.lol.beapi.lolbeapi.modules.catalog.domain.Algorithm;
import com.lol.beapi.lolbeapi.modules.catalog.repository.AlgorithmRepository;
import com.lol.beapi.lolbeapi.modules.game.domain.GameStage;
import com.lol.beapi.lolbeapi.modules.game.domain.GameType;
import com.lol.beapi.lolbeapi.modules.game.event.GameEventPublisher;
import com.lol.beapi.lolbeapi.modules.game.web.request.BanPickRequest;
import com.lol.beapi.lolbeapi.modules.game.web.response.GameStateResponse;
import com.lol.beapi.lolbeapi.modules.game.web.response.InventoryResponse;
import com.lol.beapi.lolbeapi.state.game.dto.GameBanRecord;
import com.lol.beapi.lolbeapi.state.game.dto.GamePickRecord;
import com.lol.beapi.lolbeapi.state.game.dto.GameState;
import com.lol.beapi.lolbeapi.state.game.store.BanPickStateStore;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GameBanPickService {

    private final GameStateStore gameStateStore;
    private final AlgorithmRepository algorithmRepository;
    private final BanPickStateStore banPickStateStore;
    private final GameInventoryService gameInventoryService;
    private final GameEventPublisher gameEventPublisher;

    @Transactional(readOnly = true)
    public GameStateResponse submitBan(UUID gameId, UUID userId, BanPickRequest request) {
        GameState game = gameStateStore.getGame(gameId)
                .orElseThrow(() -> new BusinessException(ErrorCode.GAME_NOT_FOUND));

        if (!GameStage.BAN.name().equals(game.stage())) {
            throw new BusinessException(ErrorCode.INVALID_STAGE_ACTION);
        }

        gameStateStore.getGamePlayer(gameId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_GAME_PARTICIPANT));

        UUID algorithmId = UUID.fromString(request.algorithmId());
        Algorithm algorithm = algorithmRepository.findById(algorithmId)
                .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_FAILED));

        if (!algorithm.isActive()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "사용 불가능한 알고리즘입니다.");
        }

        if (game.stageDeadlineAt() != null && !game.stageDeadlineAt().isAfter(Instant.now())) {
            throw new BusinessException(ErrorCode.INVALID_STAGE_ACTION);
        }

        if (!banPickStateStore.markBanSubmitted(gameId, userId)) {
            throw new BusinessException(ErrorCode.DUPLICATED_BAN);
        }

        Instant submittedAt = Instant.now();
        GameBanRecord gameBan = new GameBanRecord(UUID.randomUUID(), gameId, userId, algorithmId, submittedAt);
        banPickStateStore.saveBan(gameBan);

        gameEventPublisher.gameBanSubmitted(gameId, game.roomId(), userId, algorithmId, submittedAt);

        return getGameState(gameId, userId);
    }

    @Transactional(readOnly = true)
    public GameStateResponse submitPick(UUID gameId, UUID userId, BanPickRequest request) {
        GameState game = gameStateStore.getGame(gameId)
                .orElseThrow(() -> new BusinessException(ErrorCode.GAME_NOT_FOUND));

        if (!GameStage.PICK.name().equals(game.stage())) {
            throw new BusinessException(ErrorCode.INVALID_STAGE_ACTION);
        }

        gameStateStore.getGamePlayer(gameId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_GAME_PARTICIPANT));

        UUID algorithmId = UUID.fromString(request.algorithmId());
        Algorithm algorithm = algorithmRepository.findById(algorithmId)
                .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_FAILED));

        if (!algorithm.isActive()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "사용 불가능한 알고리즘입니다.");
        }

        // 밴된 알고리즘을 선택했는지 검증
        UUID finalBannedAlgorithmId = game.finalBannedAlgorithmId();
        if (finalBannedAlgorithmId != null && finalBannedAlgorithmId.equals(algorithmId)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "이미 밴된 알고리즘은 선택할 수 없습니다.");
        }

        if (game.stageDeadlineAt() != null && !game.stageDeadlineAt().isAfter(Instant.now())) {
            throw new BusinessException(ErrorCode.INVALID_STAGE_ACTION);
        }

        if (!banPickStateStore.markPickSubmitted(gameId, userId)) {
            throw new BusinessException(ErrorCode.DUPLICATED_PICK);
        }

        Instant submittedAt = Instant.now();
        GamePickRecord gamePick = new GamePickRecord(UUID.randomUUID(), gameId, userId, algorithmId, submittedAt);
        banPickStateStore.savePick(gamePick);

        gameEventPublisher.gamePickSubmitted(gameId, game.roomId(), userId, algorithmId, submittedAt);

        return getGameState(gameId, userId);
    }

    public GameStateResponse getGameState(UUID gameId, UUID userId) {
        GameState game = gameStateStore.getGame(gameId)
                .orElseThrow(() -> new BusinessException(ErrorCode.GAME_NOT_FOUND));

        boolean isRanked = GameType.RANKED.name().equals(game.gameType());
        int coin = isRanked ? gameInventoryService.calculateCoin(gameId, userId) : 0;
        InventoryResponse inventory = isRanked
                ? gameInventoryService.calculateInventory(gameId, userId)
                : InventoryResponse.empty();

        return GameStateResponse.of(game, gameStateStore.getGamePlayers(gameId), coin, inventory);
    }
}
