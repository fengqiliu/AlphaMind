package com.alphamind.news.service;

import com.alphamind.cache.TieredSnapshotCache;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Optional;

/**
 * 新闻缓存。Redis 是共享缓存，本地 Map 是 Redis 不可用时的进程内降级，结构与行情缓存一致。
 * 新闻变化比行情慢，fresh TTL 默认 10 分钟；Redis 键保留到 staleMaxAge，
 * 新闻源失败时仍可显式返回带过期标记的最后成功数据。
 */
@Service
public class NewsCacheService {

    private static final String NEWS_PREFIX = "alphamind:news:snapshot:";

    @Value("${alphamind.news.cache.fresh-ttl-seconds:600}")
    private long freshTtlSeconds;

    @Value("${alphamind.news.cache.stale-max-age-seconds:604800}")
    private long staleMaxAgeSeconds;

    private final TieredSnapshotCache<NewsSnapshot> cache;

    public NewsCacheService(RedisTemplate<String, Object> redisTemplate, ObjectMapper objectMapper) {
        this.cache = new TieredSnapshotCache<>("新闻", NEWS_PREFIX, NewsSnapshot.class,
                NewsSnapshot::stockCode, NewsSnapshot::retrievedAt, redisTemplate, objectMapper,
                () -> freshTtlSeconds, () -> staleMaxAgeSeconds, Clock.systemUTC());
    }

    public Optional<CacheHit> getFresh(String stockCode) {
        return cache.fresh(stockCode).map(hit -> new CacheHit(hit.value(), hit.ageSeconds()));
    }

    public Optional<CacheHit> getStale(String stockCode) {
        return cache.stale(stockCode).map(hit -> new CacheHit(hit.value(), hit.ageSeconds()));
    }

    public void put(NewsSnapshot snapshot) {
        cache.put(snapshot);
    }

    public record CacheHit(NewsSnapshot snapshot, long ageSeconds) {}
}
