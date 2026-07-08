package com.lol.beapi.lolbeapi.modules.game.repository;

import com.lol.beapi.lolbeapi.modules.game.domain.SpellUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface SpellUsageRepository extends JpaRepository<SpellUsage, UUID> {

    @Query("""
        SELECT u.spellId, COUNT(u)
        FROM SpellUsage u
        WHERE u.gameId = :gameId AND u.userId = :userId
        GROUP BY u.spellId
        """)
    List<Object[]> findSpellUsageCountsByGameIdAndUserId(@Param("gameId") UUID gameId,
                                                         @Param("userId") UUID userId);

    @Query("""
            SELECT COUNT(u)
            FROM SpellUsage u
            WHERE u.gameId = :gameId AND u.userId = :userId AND u.spellId = :spellId
            """)
    long countByGameIdAndUserIdAndSpellId(@Param("gameId") UUID gameId,
                                          @Param("userId") UUID userId,
                                          @Param("spellId") UUID spellId);
}
