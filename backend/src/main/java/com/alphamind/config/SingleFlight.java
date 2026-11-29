package com.alphamind.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * 同一任务同一时刻只跑一轮。定时触发与手动触发端点共用同一个实例，
 * 上一轮未结束时新的触发直接跳过——手动端点据此返回 409。
 *
 * <p>每个定时任务持有一个实例，日志里用 {@code name} 指明是哪项任务。
 */
public final class SingleFlight {

    private static final Logger log = LoggerFactory.getLogger(SingleFlight.class);

    private final String name;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public SingleFlight(String name) {
        this.name = name;
    }

    /** 跑一轮；上一轮未结束或本轮抛出 {@link RuntimeException} 时返回 empty（异常记错误日志，不外抛）。 */
    public <T> Optional<T> run(Supplier<T> task) {
        return tryRun(() -> {
            try {
                return task.get();
            } catch (RuntimeException e) {
                log.error("{}失败", name, e);
                return null;
            }
        });
    }

    /** 跑一轮；上一轮未结束或结果为 null 时返回 empty。异常照常抛出，调用方自行处理。 */
    public <T> Optional<T> tryRun(Supplier<T> task) {
        if (!running.compareAndSet(false, true)) {
            log.warn("{}仍在运行，跳过本次触发", name);
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(task.get());
        } finally {
            running.set(false);
        }
    }
}
