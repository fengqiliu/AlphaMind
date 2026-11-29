package com.alphamind.fundamental.service;

import com.alphamind.cache.TieredSnapshotCache;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Optional;

/**
 * 财报/估值缓存，结构与新闻缓存一致：Redis 共享缓存 + 本地 Map 降级。
 * 估值按交易日更新、财报按季度更新，fresh TTL 默认 6 小时；数据源失败时可返回 30 天内带过期标记的最后成功数据。
 */
@Service
public class FundamentalCacheService {

    private static final String PREFIX = "alphamind:fundamental:snapshot:";

    @Value("${alphamind.fundamental.cache.fresh-ttl-seconds:21600}")
    private long freshTtlSeconds;

    @Value("${alphamind.fundamental.cache.stale-max-age-seconds:2592000}")
    private long staleMaxAgeSeconds;

    private final TieredSnapshotCache<FundamentalSnapshot> cache;

    public FundamentalCacheService(RedisTemplate<String, Object> redisTemplate, ObjectMapper objectMapper) {
        this.cache = new TieredSnapshotCache<>("财报", PREFIX, FundamentalSnapshot.class,
                FundamentalSnapshot::stockCode, FundamentalSnapshot::retrievedAt, redisTemplate, objectMapper,
                () -> freshTtlSeconds, () -> staleMaxAgeSeconds, Clock.systemUTC());
    }

    public Optional<CacheHit> getFresh(String stockCode) {
        return cache.fresh(stockCode).map(hit -> new CacheHit(hit.value(), hit.ageSeconds()));
    }

    public Optional<CacheHit> getStale(String stockCode) {
        return cache.stale(stockCode).map(hit -> new CacheHit(hit.value(), hit.ageSeconds()));
    }

    public void put(FundamentalSnapshot snapshot) {
        cache.put(snapshot);
    }

    public record CacheHit(FundamentalSnapshot snapshot, long ageSeconds) {}
}
