package com.alphamind.config;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** 所有定时任务（价格提醒、信号账本、组合快照、持仓体检、新闻存档）共用的单飞语义。 */
class SingleFlightTest {
    @Test
    void overlappingRunIsSkippedWhileTheFirstStillRuns() throws Exception {
        var flight = new SingleFlight("测试任务");
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var first = CompletableFuture.supplyAsync(() -> flight.run(() -> {
            started.countDown();
            try {
                release.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return 3;
        }));
        assertTrue(started.await(2, TimeUnit.SECONDS));

        assertTrue(flight.run(() -> 99).isEmpty(), "上一轮还没结束时跳过");
        release.countDown();
        assertEquals(3, first.get().orElseThrow());
        assertEquals(99, flight.run(() -> 99).orElseThrow(), "上一轮结束后可以再跑");
    }

    @Test
    void failureIsContainedAndReleasesTheLock() {
        var flight = new SingleFlight("测试任务");
        assertTrue(flight.<Integer>run(() -> { throw new IllegalStateException("db down"); }).isEmpty());
        assertEquals(1, flight.run(() -> 1).orElseThrow(), "失败后锁已释放");
    }

    @Test
    void separateTasksDoNotBlockEachOther() throws Exception {
        var a = new SingleFlight("任务 A");
        var b = new SingleFlight("任务 B");
        var release = new CountDownLatch(1);
        var started = new CountDownLatch(1);
        var running = CompletableFuture.supplyAsync(() -> a.run(() -> {
            started.countDown();
            try {
                release.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return 1;
        }));
        assertTrue(started.await(2, TimeUnit.SECONDS));
        assertEquals(2, b.run(() -> 2).orElseThrow());
        release.countDown();
        running.get();
    }
}
