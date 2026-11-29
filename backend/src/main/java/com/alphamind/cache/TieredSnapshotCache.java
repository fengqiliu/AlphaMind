package com.alphamind.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * 外部数据快照的两级缓存：Redis 是共享缓存，进程内 Map 是 Redis 不可用时的降级。
 * 行情、财报、新闻缓存都用它，各自只决定键前缀与 TTL。
 *
 * <ul>
 *   <li>写入：先写本地，再把 JSON 字符串写入 Redis，键保留到 staleMaxAge；Redis 失败只记日志。</li>
 *   <li>读取：优先 Redis（兼容早期直接存对象的值），读到后回填本地；Redis 失败时读本地。</li>
 *   <li>年龄按快照自带的 retrievedAt 计算；超过 staleMaxAge 视为不存在并从本地驱逐。</li>
 * </ul>
 *
 * <p>"新鲜"与"过期但可用"由调用方通过 {@link #fresh} / {@link #stale} 区分；
 * 过期数据必须由调用方显式标注后才能返回给用户。TTL 在每次调用时读取，配置可在构造后注入。
 */
public final class TieredSnapshotCache<T> {

    private static final Logger log = LoggerFactory.getLogger(TieredSnapshotCache.class);

    /** 命中的快照及其年龄（秒）。 */
    public record Hit<T>(T value, long ageSeconds) {}

    private final String label;
    private final String prefix;
    private final Class<T> type;
    private final Function<T, String> keyOf;
    private final Function<T, Instant> retrievedAt;
    private final RedisTemplate<String, Object> redis;
    private final ObjectMapper objectMapper;
    private final LongSupplier freshTtlSeconds;
    private final LongSupplier staleMaxAgeSeconds;
    private final Clock clock;
    private final ConcurrentHashMap<String, T> local = new ConcurrentHashMap<>();

    /**
     * @param label 日志中的中文名称，例如"行情"
     * @param prefix Redis 键前缀，键为 prefix + keyOf(value)
     */
    public TieredSnapshotCache(String label, String prefix, Class<T> type,
                               Function<T, String> keyOf, Function<T, Instant> retrievedAt,
                               RedisTemplate<String, Object> redis, ObjectMapper objectMapper,
                               LongSupplier freshTtlSeconds, LongSupplier staleMaxAgeSeconds, Clock clock) {
        this.label = label;
        this.prefix = prefix;
        this.type = type;
        this.keyOf = keyOf;
        this.retrievedAt = retrievedAt;
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.freshTtlSeconds = freshTtlSeconds;
        this.staleMaxAgeSeconds = staleMaxAgeSeconds;
        this.clock = clock;
    }

    /** 年龄不超过 freshTtl 的快照。 */
    public Optional<Hit<T>> fresh(String key) {
        long ttl = freshTtlSeconds.getAsLong();
        return read(key).filter(hit -> hit.ageSeconds() <= ttl);
    }

    /** 年龄不超过 staleMaxAge 的快照（包含新鲜的）。 */
    public Optional<Hit<T>> stale(String key) {
        long maxAge = staleMaxAgeSeconds.getAsLong();
        return read(key).filter(hit -> hit.ageSeconds() <= maxAge);
    }

    public void put(T value) {
        String key = keyOf.apply(value);
        local.put(key, value);
        try {
            redis.opsForValue().set(prefix + key, objectMapper.writeValueAsString(value),
                    Duration.ofSeconds(Math.max(1, staleMaxAgeSeconds.getAsLong())));
        } catch (RuntimeException | JsonProcessingException e) {
            log.warn("Redis {}缓存写入失败，保留本地缓存: key={}{}, reason={}", label, prefix, key, e.getMessage());
        }
    }

    private Optional<Hit<T>> read(String key) {
        T value = readRedis(key).orElseGet(() -> local.get(key));
        if (value == null || retrievedAt.apply(value) == null) {
            return Optional.empty();
        }
        long ageSeconds = Math.max(0, Duration.between(retrievedAt.apply(value), clock.instant()).getSeconds());
        if (ageSeconds > staleMaxAgeSeconds.getAsLong()) {
            local.remove(key, value);
            return Optional.empty();
        }
        return Optional.of(new Hit<>(value, ageSeconds));
    }

    private Optional<T> readRedis(String key) {
        try {
            Object cached = redis.opsForValue().get(prefix + key);
            T value = type.isInstance(cached) ? type.cast(cached)
                    : cached instanceof String json && !json.isBlank() ? objectMapper.readValue(json, type)
                    : null;
            if (value != null) {
                local.put(key, value);
                return Optional.of(value);
            }
        } catch (RuntimeException | JsonProcessingException e) {
            log.debug("Redis {}缓存读取失败，尝试本地缓存: key={}{}, reason={}", label, prefix, key, e.getMessage());
        }
        return Optional.empty();
    }
}
