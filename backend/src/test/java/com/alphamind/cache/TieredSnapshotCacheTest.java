package com.alphamind.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 固定行情、财报、新闻三个缓存共用的两级缓存行为。 */
class TieredSnapshotCacheTest {

    record Snap(String code, Instant retrievedAt, int value) {}

    private static final Instant NOW = Instant.parse("2026-11-30T02:00:00Z");
    private static final String PREFIX = "test:snap:";

    private final Map<String, Object> store = new HashMap<>();
    private final Map<String, Duration> ttls = new HashMap<>();
    private final AtomicReference<RuntimeException> redisFailure = new AtomicReference<>();
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private TieredSnapshotCache<Snap> cache;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        RedisTemplate<String, Object> redis = mock(RedisTemplate.class);
        ValueOperations<String, Object> ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        doAnswer(inv -> {
            if (redisFailure.get() != null) throw redisFailure.get();
            store.put(inv.getArgument(0), inv.getArgument(1));
            ttls.put(inv.getArgument(0), inv.getArgument(2));
            return null;
        }).when(ops).set(anyString(), any(), any(Duration.class));
        when(ops.get(anyString())).thenAnswer(inv -> {
            if (redisFailure.get() != null) throw redisFailure.get();
            return store.get(inv.<String>getArgument(0));
        });
        cache = new TieredSnapshotCache<>("测试", PREFIX, Snap.class, Snap::code, Snap::retrievedAt,
                redis, mapper, () -> 30, () -> 3600, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void putStoresJsonInRedisUntilStaleMaxAgeAndReadsItBack() {
        Snap snap = new Snap("600519", NOW.minusSeconds(5), 1);
        cache.put(snap);

        assertTrue(store.get(PREFIX + "600519") instanceof String, "Redis 中存 JSON 字符串");
        assertEquals(Duration.ofSeconds(3600), ttls.get(PREFIX + "600519"));
        var hit = cache.fresh("600519").orElseThrow();
        assertEquals(snap, hit.value());
        assertEquals(5, hit.ageSeconds());
    }

    @Test
    void freshAndStaleAreDecidedByAgeFromRetrievedAt() {
        cache.put(new Snap("600519", NOW.minusSeconds(60), 1));

        assertTrue(cache.fresh("600519").isEmpty(), "超过 freshTtl 不算新鲜");
        assertEquals(60, cache.stale("600519").orElseThrow().ageSeconds(), "仍在 staleMaxAge 内");
    }

    @Test
    void olderThanStaleMaxAgeIsAMissInRedisAndLocal() {
        cache.put(new Snap("600519", NOW.minusSeconds(4000), 1));

        assertTrue(cache.stale("600519").isEmpty(), "Redis 中的超龄快照不可用");
        store.clear();
        assertTrue(cache.stale("600519").isEmpty(), "本地的超龄快照也不可用");
    }

    @Test
    void redisWriteFailureKeepsTheLocalCopy() {
        redisFailure.set(new IllegalStateException("redis down"));
        cache.put(new Snap("600519", NOW.minusSeconds(5), 1));

        assertEquals(1, cache.fresh("600519").orElseThrow().value().value());
    }

    @Test
    void redisReadFailureFallsBackToLocal() {
        cache.put(new Snap("600519", NOW.minusSeconds(5), 2));
        redisFailure.set(new IllegalStateException("redis down"));

        assertEquals(2, cache.fresh("600519").orElseThrow().value().value());
    }

    @Test
    void redisValueWinsOverLocalAndIsCopiedBack() throws Exception {
        cache.put(new Snap("600519", NOW.minusSeconds(5), 1));
        store.put(PREFIX + "600519", mapper.writeValueAsString(new Snap("600519", NOW.minusSeconds(3), 9)));

        assertEquals(9, cache.fresh("600519").orElseThrow().value().value(), "共享缓存优先");
        redisFailure.set(new IllegalStateException("redis down"));
        assertEquals(9, cache.fresh("600519").orElseThrow().value().value(), "读到的值已回填本地");
    }

    @Test
    void legacyDirectObjectValuesAreAccepted() {
        store.put(PREFIX + "600519", new Snap("600519", NOW.minusSeconds(1), 7));

        assertEquals(7, cache.fresh("600519").orElseThrow().value().value());
    }

    @Test
    void missingRetrievedAtOrUnknownKeyIsAMiss() {
        cache.put(new Snap("600519", null, 1));

        assertTrue(cache.stale("600519").isEmpty());
        assertTrue(cache.stale("000001").isEmpty());
    }
}
