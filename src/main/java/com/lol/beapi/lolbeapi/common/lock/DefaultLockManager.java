package com.lol.beapi.lolbeapi.common.lock;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

@Component
public class DefaultLockManager implements LockManager {

    private final ConcurrentHashMap<String, ReentrantLock> locks = new ConcurrentHashMap<>();

    private ReentrantLock lockFor(String key) {
        return locks.computeIfAbsent(key, k -> new ReentrantLock());
    }

    @Override
    public <T> T runWithLock(String key, Duration ttl, Supplier<T> action) {
        ReentrantLock lock = lockFor(key);
        lock.lock();

        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public boolean tryRunWithLock(String key, Duration ttl, Runnable action) {
        ReentrantLock lock = lockFor(key);

        if (!lock.tryLock()) return false;

        try {
            action.run();
            return true;
        } finally {
            lock.unlock();
        }

    }
}
