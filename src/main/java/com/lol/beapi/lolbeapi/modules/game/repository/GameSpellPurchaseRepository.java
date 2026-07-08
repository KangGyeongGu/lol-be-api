package com.lol.beapi.lolbeapi.modules.game.repository;

import com.lol.beapi.lolbeapi.modules.game.domain.GameSpellPurchase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface GameSpellPurchaseRepository extends JpaRepository<GameSpellPurchase, UUID> {

    /**
     * 한 게임에서 특정 유저가 구매한 모든 스펠의 총 지출액.
     * */
    @Query("""
            SELECT COALESCE(SUM(p.totalPrice), 0)
            FROM GameSpellPurchase p
            WHERE p.gameId = :gameId AND p.userId = :userId
            """)
    int sumTotalPriceByGameIdAndUserId(@Param("gameId") UUID gameId,
                                       @Param("userId") UUID userId);

    /**
     * 한 게임에서 특정 유저가 구매한 스펠 종류별 수량 합계.
     * */
    @Query("""
            SELECT p.spellId, SUM(p.quantity)
            FROM GameSpellPurchase p
            WHERE p.gameId = :gameId AND p.userId = :userId
            GROUP BY p.spellId
            """)
    List<Object[]> findSpellQuantitiesByGameIdAndUserId(@Param("gameId") UUID gameId,
                                                        @Param("userId") UUID userId);


    /**
     * 한 게임에서 특정 유저가 구매한 서로 다른 스펠 종류 수.
     * */
    @Query("""
            SELECT COUNT(DISTINCT p.spellId)
            FROM GameSpellPurchase p
            WHERE p.gameId = :gameId AND p.userId = :userId
            """)
    long countDistinctSpellTypesByGameIdAndUserId(@Param("gameId") UUID gameId,
                                                  @Param("userId") UUID userId);

    /**
     * 한 게임에서 특정 유저가 특정 스펠 하나를 구매한 총 수량.
     * */
    @Query("""
            SELECT COALESCE(SUM(p.quantity), 0)
            FROM GameSpellPurchase p
            WHERE p.gameId = :gameId AND p.userId = :userId AND p.spellId = :spellId
            """)
    int sumQuantityByGameIdAndUserIdAndSpellId(@Param("gameId") UUID gameId,
                                               @Param("userId") UUID userId,
                                               @Param("spellId") UUID spellId);
}
