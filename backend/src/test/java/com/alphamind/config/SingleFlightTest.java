package com.alphamind.config;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SingleFlightTest {

    @Test
    void overlappingRunIsSkippedUntilTheFirstFinishes() throws Exception {
        var flight = new SingleFlight("测试任务");
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var first = CompletableFuture.supplyAsync(() -> flight.run(() -> {
            started.countDown();
            await(release);
            return "first";
        }));
        assertTrue(started.await(2, TimeUnit.SECONDS));

        assertTrue(flight.run(() -> "second").isEmpty(), "上一轮还没结束时跳过");
        assertTrue(flight.tryRun(() -> "second").isEmpty(), "tryRun 同样跳过");

        release.countDown();
        assertEquals(Optional.of("first"), first.get(2, TimeUnit.SECONDS));
        assertEquals(Optional.of("third"), flight.run(() -> "third"), "结束后可以再跑");
    }

    @Test
    void runContainsFailuresAndReleasesTheLock() {
        var flight = new SingleFlight("测试任务");
        assertTrue(flight.run(() -> { throw new IllegalStateException("db down"); }).isEmpty());
        assertEquals(Optional.of(1), flight.run(() -> 1), "失败后锁已释放");
    }

    @Test
    void tryRunPropagatesFailuresAndReleasesTheLock() {
        var flight = new SingleFlight("测试任务");
        assertThrows(IllegalStateException.class, () -> flight.tryRun(() -> { throw new IllegalStateException("boom"); }));
        assertEquals(Optional.of(1), flight.tryRun(() -> 1), "失败后锁已释放");
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
