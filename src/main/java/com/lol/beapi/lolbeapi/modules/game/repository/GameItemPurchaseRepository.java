package com.lol.beapi.lolbeapi.modules.game.repository;

import com.lol.beapi.lolbeapi.modules.game.domain.GameItemPurchase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface GameItemPurchaseRepository extends JpaRepository<GameItemPurchase, UUID> {

    /**
     * 하나의 게임에서 특정 유저가 구매한 모든 아이템의 총 지출액.
     * */
    @Query("""
            SELECT COALESCE(SUM(p.totalPrice), 0)
            FROM  GameItemPurchase p
            WHERE p.gameId = :gameId AND p.userId = :userId
            """)
    int sumTotalPriceByGameIdAndUserId(@Param("gameId") UUID gameId,
                                       @Param("userId") UUID userId);


    /**
     * 한 게임에서 특정 유저가 구매한 아이템 종류별 수량 합계.
     * */
    @Query("""
            SELECT p.itemId, SUM(p.quantity)
            FROM GameItemPurchase p
            WHERE p.gameId = :gameId AND p.userId = :userId
            GROUP BY p.itemId
            """)
    List<Object[]> findItemQuantitiesByGameIdAndUserId(@Param("gameId") UUID gameId,
                                                       @Param("userId") UUID userId);

    /**
     * 한 게임에서 특정 유저가 구매한 서로 다른 아이템 종류 수.
     * */
    @Query("""
            SELECT COUNT(DISTINCT p.itemId)
            FROM GameItemPurchase p
            WHERE p.gameId = :gameId AND p.userId = :userId
            """)
    long countDistinctItemTypesByGameIdAndUserId(@Param("gameId") UUID gameId,
                                                 @Param("userId") UUID userId);
}
