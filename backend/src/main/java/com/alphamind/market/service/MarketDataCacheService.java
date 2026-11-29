package com.alphamind.market.service;

import com.alphamind.cache.TieredSnapshotCache;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Optional;

/**
 * 行情缓存。Redis 是共享缓存，本地 Map 是 Redis 不可用时的进程内降级。
 * Redis 键保留到 staleMaxAge，因此上游失败时仍可显式返回带过期标记的最后成功数据。
 *
 * <p>缓存两类对象，各自独立命名空间：
 * <ul>
 *   <li>{@link MarketDataSnapshot}——报价 + 日 K 线，供完整分析流程使用</li>
 *   <li>{@link QuoteSnapshot}——仅报价，供股票搜索、自选股、周荐这类只要价格的场景使用，
 *       避免为了一个价格去拉 60 根 K 线</li>
 * </ul>
 */
@Service
public class MarketDataCacheService {

    private static final String SNAPSHOT_PREFIX = "alphamind:market:snapshot:";
    private static final String QUOTE_PREFIX = "alphamind:market:quote:";

    @Value("${alphamind.market.cache.fresh-ttl-seconds:30}")
    private long freshTtlSeconds;

    @Value("${alphamind.market.cache.stale-max-age-seconds:86400}")
    private long staleMaxAgeSeconds;

    private final TieredSnapshotCache<MarketDataSnapshot> snapshots;
    private final TieredSnapshotCache<QuoteSnapshot> quotes;

    public MarketDataCacheService(RedisTemplate<String, Object> redisTemplate, ObjectMapper objectMapper) {
        this.snapshots = new TieredSnapshotCache<>("行情", SNAPSHOT_PREFIX, MarketDataSnapshot.class,
                MarketDataSnapshot::stockCode, MarketDataSnapshot::retrievedAt, redisTemplate, objectMapper,
                () -> freshTtlSeconds, () -> staleMaxAgeSeconds, Clock.systemUTC());
        this.quotes = new TieredSnapshotCache<>("行情", QUOTE_PREFIX, QuoteSnapshot.class,
                QuoteSnapshot::stockCode, QuoteSnapshot::retrievedAt, redisTemplate, objectMapper,
                () -> freshTtlSeconds, () -> staleMaxAgeSeconds, Clock.systemUTC());
    }

    // ── 完整快照（报价 + K 线）────────────────────────────────────────────────

    public Optional<CacheHit> getFresh(String stockCode) {
        return snapshots.fresh(stockCode).map(hit -> new CacheHit(hit.value(), hit.ageSeconds()));
    }

    public Optional<CacheHit> getStale(String stockCode) {
        return snapshots.stale(stockCode).map(hit -> new CacheHit(hit.value(), hit.ageSeconds()));
    }

    public void put(MarketDataSnapshot snapshot) {
        snapshots.put(snapshot);
    }

    // ── 仅报价 ───────────────────────────────────────────────────────────────

    public Optional<QuoteCacheHit> getFreshQuote(String stockCode) {
        return quotes.fresh(stockCode).map(hit -> new QuoteCacheHit(hit.value(), hit.ageSeconds()));
    }

    public Optional<QuoteCacheHit> getStaleQuote(String stockCode) {
        return quotes.stale(stockCode).map(hit -> new QuoteCacheHit(hit.value(), hit.ageSeconds()));
    }

    public void putQuote(QuoteSnapshot snapshot) {
        quotes.put(snapshot);
    }

    public record CacheHit(MarketDataSnapshot snapshot, long ageSeconds) {}

    public record QuoteCacheHit(QuoteSnapshot snapshot, long ageSeconds) {}
}
