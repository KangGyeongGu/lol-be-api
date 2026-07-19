package com.lol.beapi.lolbeapi.state.game.store;

import com.lol.beapi.lolbeapi.state.game.dto.GamePlayerState;
import com.lol.beapi.lolbeapi.state.game.dto.GameSnapshot;
import com.lol.beapi.lolbeapi.state.game.dto.GameState;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GameStateStore {

    void saveGame(GameState game);

    Optional<GameState> getGame(UUID gameId);

    void deleteGame(UUID gameId);

    List<UUID> getAllActiveGameIds();

    List<UUID> getDueGameIds(Instant now);

    List<GameSnapshot> getGameSnapshots(List<UUID> gameIds);

    void saveGamePlayer(GamePlayerState player);

    void saveGamePlayers(List<GamePlayerState> players);

    Optional<GamePlayerState> getGamePlayer(UUID gameId, UUID userId);

    Optional<GamePlayerState> getGamePlayerByPlayerId(UUID gameId, UUID playerId);

    List<GamePlayerState> getGamePlayers(UUID gameId);

    boolean markShopPurchaseSubmitted(UUID gameId, UUID userId);
}
