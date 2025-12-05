package com.ahmadda.application.lock;

import java.util.function.Supplier;

public interface DistributedLockKeeper {

    <T> T executeWithLock(String lockName, int waitTime, int leaseTime, Supplier<T> supplier);

    void executeWithLock(String lockName, int waitTime, int leaseTime, Runnable runnable);
}
