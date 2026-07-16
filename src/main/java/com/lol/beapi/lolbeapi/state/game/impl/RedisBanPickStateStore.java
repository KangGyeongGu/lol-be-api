package com.lol.beapi.lolbeapi.state.game.impl;

import com.lol.beapi.lolbeapi.state.common.RedisKeyBuilder;
import com.lol.beapi.lolbeapi.state.game.dto.GameBanRecord;
import com.lol.beapi.lolbeapi.state.game.dto.GamePickRecord;
import com.lol.beapi.lolbeapi.state.game.store.BanPickStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@Primary
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisBanPickStateStore implements BanPickStateStore {

    private final RedisTemplate<String, Object> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public boolean markBanSubmitted(UUID gameId, UUID userId) {
        Long added = stringRedisTemplate.opsForSet().add(RedisKeyBuilder.banSubmitted(gameId), userId.toString());
        return Long.valueOf(1L).equals(added);
    }

    @Override
    public boolean markPickSubmitted(UUID gameId, UUID userId) {
        Long added = stringRedisTemplate.opsForSet().add(RedisKeyBuilder.pickSubmitted(gameId), userId.toString());
        return Long.valueOf(1L).equals(added);
    }

    @Override
    public void saveBan(GameBanRecord ban) {
        redisTemplate.opsForList().rightPush(RedisKeyBuilder.bans(ban.gameId()), ban);
    }

    @Override
    public List<GameBanRecord> getBans(UUID gameId) {
        List<Object> values = redisTemplate.opsForList().range(RedisKeyBuilder.bans(gameId), 0, -1);
        if (values == null) return List.of();

        return values.stream()
                .map(v -> (GameBanRecord) v)
                .toList();
    }

    @Override
    public void savePick(GamePickRecord pick) {
        redisTemplate.opsForList().rightPush(RedisKeyBuilder.picks(pick.gameId()), pick);
    }

    @Override
    public List<GamePickRecord> getPicks(UUID gameId) {
        List<Object> values = redisTemplate.opsForList().range(RedisKeyBuilder.picks(gameId), 0, -1);
        if (values == null) return List.of();

        return values.stream()
                .map(v -> (GamePickRecord) v)
                .toList();
    }

    @Override
    public void clear(UUID gameId) {
        redisTemplate.delete(List.of(
                RedisKeyBuilder.banSubmitted(gameId),
                RedisKeyBuilder.pickSubmitted(gameId),
                RedisKeyBuilder.bans(gameId),
                RedisKeyBuilder.picks(gameId)));
    }
}
