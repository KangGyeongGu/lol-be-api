package com.lol.beapi.lolbeapi.modules.game.repository;

import com.lol.beapi.lolbeapi.modules.game.domain.ItemUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ItemUsageRepository extends JpaRepository<ItemUsage, UUID> {

    /**
     * 한 게임에서 특정 유저가 사용한 아이템 종류별 사용 횟수.
     * */
    @Query("""
            SELECT u.itemId, COUNT(u)
            FROM ItemUsage u
            WHERE u.gameId = :gameId AND u.fromUserId = :userId
            GROUP BY u.itemId
            """)
    List<Object[]> findItemUsageCountsByGameIdAndFromUserId(@Param("gameId") UUID gameId,
                                                            @Param("userId") UUID userId);

    /**
     * 한 게임에서 특정 유저가 특정 아이템 하나를 사용한 총 횟수.
     * */
    @Query("""
            SELECT COUNT(u)
            FROM ItemUsage u
            WHERE u.gameId = :gameId AND u.fromUserId = :userId AND u.itemId = :itemId
            """)
    long countByGameIdAndFromUserIdAndItemId(@Param("gameId") UUID gameId,
                                             @Param("userId") UUID userId,
                                             @Param("itemId") UUID itemId);
}
