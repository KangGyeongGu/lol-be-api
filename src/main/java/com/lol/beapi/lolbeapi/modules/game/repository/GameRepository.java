package com.lol.beapi.lolbeapi.modules.game.repository;

import com.lol.beapi.lolbeapi.modules.game.domain.Game;
import com.lol.beapi.lolbeapi.modules.game.domain.GameStage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface GameRepository extends JpaRepository<Game, UUID> {

    @Modifying
    @Query(
            "UPDATE Game g SET g.stage = :finished, g.finishedAt = :finishedAt "
            + "WHERE g.id = :gameId AND g.stage <> :finished"
    )
    int markFinishedIfNotYet(
            @Param("gameId") UUID gameId,
            @Param("finished")GameStage finished,
            @Param("finishedAt")Instant finishedAt
            );
}
