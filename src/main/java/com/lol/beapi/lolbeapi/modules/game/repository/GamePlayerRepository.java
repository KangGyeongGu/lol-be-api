package com.lol.beapi.lolbeapi.modules.game.repository;

import com.lol.beapi.lolbeapi.modules.game.domain.GamePlayer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface GamePlayerRepository extends JpaRepository<GamePlayer, UUID> {

    List<GamePlayer> findByGameId(UUID gameId);

    /**
     * 유저가 완료한 RANKED 게임 수 집계
     * */
    @Query(
            "SELECT COUNT(gp) FROM GamePlayer gp JOIN Game g ON g.id = gp.gameId "
            + "WHERE gp.userId = :userId "
            + "AND g.gameType = 'RANKED' AND g.finishedAt IS NOT NULL"
    )
    long countFinishedRankedGames(@Param("userId") UUID userId);
}
