package com.lol.beapi.lolbeapi.common.lock;

import java.time.Duration;
import java.util.function.Supplier;

public interface LockManager {

    <T> T runWithLock(String key, Duration ttl, Supplier<T> action);

    default void runWithLock(String key, Duration ttl, Runnable action) {
        runWithLock(key, ttl, () -> {
            action.run();
            return null;
        });
    }

    boolean tryRunWithLock(String key, Duration ttl, Runnable action);
}
