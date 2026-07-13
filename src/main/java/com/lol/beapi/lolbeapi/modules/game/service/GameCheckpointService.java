package com.lol.beapi.lolbeapi.modules.game.service;

import com.lol.beapi.lolbeapi.modules.game.domain.*;
import com.lol.beapi.lolbeapi.modules.game.repository.*;
import com.lol.beapi.lolbeapi.modules.room.domain.Room;
import com.lol.beapi.lolbeapi.modules.room.domain.RoomHostHistory;
import com.lol.beapi.lolbeapi.modules.room.domain.RoomKick;
import com.lol.beapi.lolbeapi.modules.room.domain.RoomPlayer;
import com.lol.beapi.lolbeapi.modules.room.repository.RoomHostHistoryRepository;
import com.lol.beapi.lolbeapi.modules.room.repository.RoomKickRepository;
import com.lol.beapi.lolbeapi.modules.room.repository.RoomPlayerRepository;
import com.lol.beapi.lolbeapi.modules.room.repository.RoomRepository;
import com.lol.beapi.lolbeapi.modules.user.domain.Language;
import com.lol.beapi.lolbeapi.modules.user.repository.UserRepository;
import com.lol.beapi.lolbeapi.state.game.dto.*;
import com.lol.beapi.lolbeapi.state.game.store.BanPickStateStore;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import com.lol.beapi.lolbeapi.state.game.store.ShopStateStore;
import com.lol.beapi.lolbeapi.state.room.dto.RoomHostHistoryRecord;
import com.lol.beapi.lolbeapi.state.room.dto.RoomKickRecord;
import com.lol.beapi.lolbeapi.state.room.dto.RoomPlayerState;
import com.lol.beapi.lolbeapi.state.room.dto.RoomState;
import com.lol.beapi.lolbeapi.state.room.store.RoomStateStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class GameCheckpointService {

    private final GameStateStore gameStateStore;
    private final RoomStateStore roomStateStore;
    private final ShopStateStore shopStateStore;
    private final BanPickStateStore banPickStateStore;

    private final GameRepository gameRepository;
    private final RoomRepository roomRepository;
    private final GamePlayerRepository gamePlayerRepository;
    private final GameBanRepository gameBanRepository;
    private final GamePickRepository gamePickRepository;
    private final GameItemPurchaseRepository gameItemPurchaseRepository;
    private final GameSpellPurchaseRepository gameSpellPurchaseRepository;
    private final RoomPlayerRepository roomPlayerRepository;
    private final RoomKickRepository roomKickRepository;
    private final RoomHostHistoryRepository roomHostHistoryRepository;
    private final UserRepository userRepository;

    /**
     * 게임 시작 체크포인트
     * */
    @Transactional
    public void persistGameSkeleton(GameState game) {
        UUID gameId = game.id();
        UUID roomId = game.roomId();

        roomStateStore.getRoom(roomId).ifPresent(roomState -> {
            if (!roomRepository.existsById(roomId)) {
                roomRepository.save(toRoomEntity(roomState));
                persistRoomLobbyState(roomId);
            }
        });

        if (gameRepository.existsById(gameId)) {
            return;
        }

        gameRepository.save(Game.of(
                game.id(), game.roomId(),
                GameType.valueOf(game.gameType()), GameStage.valueOf(game.stage()),
                game.stageStartedAt(), game.stageDeadlineAt(),
                game.startedAt(), game.finishedAt(),
                game.finalBannedAlgorithmId(), game.finalPickedAlgorithmId(),
                game.createdAt()));

        for (GamePlayerState player : gameStateStore.getGamePlayers(gameId)) {
            UUID userId = player.userId();
            gamePlayerRepository.save(GamePlayer.of(gameId, userId, player.playerId(), player.scoreBefore(), player.coinBefore()));
            userRepository.findById(userId).ifPresent(u -> u.enterGame(gameId));
        }

        log.info("Game skeleton persisted at start: gameId={}", gameId);
    }

    /**
     * PLAY 진입 체크포인트
     * */
    public void persistOnPlayEntry(GameState game) {
        UUID gameId = game.id();

        Game entity = gameRepository.findById(gameId).orElse(null);
        if (entity == null || entity.getStage() == GameStage.PLAY) {
            return;
        }

        entity.enterPlay(game.stageStartedAt(),game.stageDeadlineAt(), game.finalBannedAlgorithmId(), game.finalPickedAlgorithmId());

        for (GamePlayerState player : gameStateStore.getGamePlayers(gameId)) {
            UUID userId = player.userId();
            int totalSpent = shopStateStore.sumItemSpend(gameId, userId)
                    + shopStateStore.sumSpellSpend(gameId, userId);
            if (totalSpent > 0) {
                userRepository.findById(userId).ifPresent(u -> u.addCoin(-totalSpent));
            }
        }

        for (GameBanRecord ban : banPickStateStore.getBans(gameId)) {
            gameBanRepository.save(GameBan.restore(
                    ban.id(), ban.gameId(), ban.userId(), ban.algorithmId(), ban.submittedAt()));
        }

        for (GamePickRecord pick : banPickStateStore.getPicks(gameId)) {
            gamePickRepository.save(GamePick.restore(
                    pick.id(), pick.gameId(), pick.userId(), pick.algorithmId(), pick.submittedAt()));
        }

        for (ItemPurchaseRecord itemPurchase : shopStateStore.getItemPurchase(gameId)) {
            gameItemPurchaseRepository.save(GameItemPurchase.of(
                    itemPurchase.gameId(), itemPurchase.userId(), itemPurchase.itemId(),
                    itemPurchase.quantity(), itemPurchase.unitPrice(), itemPurchase.totalPrice()));
        }

        for (SpellPurchaseRecord spellPurchase : shopStateStore.getSpellPurchase(gameId)) {
            gameSpellPurchaseRepository.save(GameSpellPurchase.of(
                    spellPurchase.gameId(), spellPurchase.userId(), spellPurchase.spellId(),
                    spellPurchase.quantity(), spellPurchase.unitPrice(), spellPurchase.totalPrice()));
        }

        log.info("Game persisted on PLAY entry: gameId={}", gameId);
    }

    private Room toRoomEntity(RoomState roomState) {
        return Room.of(
                roomState.id(), roomState.roomName(),
                GameType.valueOf(roomState.gameType()), Language.valueOf(roomState.language()),
                roomState.maxPlayers(), roomState.hostUserId(),
                roomState.createdAt(), roomState.updatedAt());
    }

    private void persistRoomLobbyState(UUID roomId) {
        for (RoomPlayerState roomPlayer : roomStateStore.getPlayers(roomId)) {
            roomPlayerRepository.save(RoomPlayer.of(
                    roomPlayer.id(), roomPlayer.roomId(), roomPlayer.userId(), roomPlayer.participantStatus(),
                    roomPlayer.joinedAt(), roomPlayer.leftAt(), roomPlayer.disconnectedAt()));
        }

        for (RoomKickRecord roomKick : roomStateStore.getKicks(roomId)) {
            roomKickRepository.save(RoomKick.of(
                    roomKick.roomId(), roomKick.userId(), roomKick.kickedByUserId(), roomKick.kickedAt()));
        }

        for (RoomHostHistoryRecord hostHistory : roomStateStore.getHostHistories(roomId)) {
            roomHostHistoryRepository.save(RoomHostHistory.of(
                    hostHistory.roomId(), hostHistory.fromUserId(), hostHistory.toUserId(), hostHistory.reason(), hostHistory.changedAt()));
        }
    }
}
