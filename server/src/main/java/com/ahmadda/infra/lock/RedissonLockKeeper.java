package com.ahmadda.infra.lock;

import com.ahmadda.application.lock.DistributedLockKeeper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Slf4j
@Component
@RequiredArgsConstructor
public class RedissonLockKeeper implements DistributedLockKeeper {

    private final RedissonClient redissonClient;

    @Override
    public <T> T executeWithLock(String lockName, int waitTime, int leaseTime, Supplier<T> supplier) {
        RLock lock = redissonClient.getLock(lockName);
        boolean acquired = false;
        try {
            acquired = lock.tryLock(waitTime, leaseTime, TimeUnit.SECONDS);
            if (!acquired) {
                log.warn("분산 락 획득 실패 락 이름 : {}", lockName);
                throw new IllegalStateException("분산락 획득에 실패했습니다. 락 이름 :" + lockName);
            }
            return supplier.get();
        } catch (InterruptedException e) {
            Thread.currentThread()
                    .interrupt();
            log.error("분산 락 획득 실패 락 이름 : {}", lockName, e);
            throw new IllegalStateException("분산락 획득에 실패했습니다. 락 이름 :" + lockName, e);
        } finally {
            if (acquired) {
                lock.unlock();
            }
        }
    }

    @Override
    public void executeWithLock(String lockName, int waitTime, int leaseTime, Runnable runnable) {
        executeWithLock(
                lockName, waitTime, leaseTime, () -> {
                    runnable.run();
                    return null;
                }
        );
    }
}
