package com.alphamind.config;

import lombok.extern.slf4j.Slf4j;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * 定时任务与其手动触发入口共用的“同一时刻只跑一轮”执行器。
 *
 * <p>上一轮未结束时跳过并返回 empty；任务抛出运行时异常时记录日志并返回 empty，不影响其他定时任务。
 * 每个任务持有自己的实例，因此定时触发与手动触发（如 {@code POST /check}）互斥，不同任务之间互不阻塞。
 */
@Slf4j
public final class SingleFlight {
    private final String name;
    private final AtomicBoolean running = new AtomicBoolean(false);

    /** @param name 任务名，用于日志：“{name}仍在运行，跳过本次触发” / “{name}失败”。 */
    public SingleFlight(String name) {
        this.name = name;
    }

    public <T> Optional<T> run(Supplier<T> task) {
        if (!running.compareAndSet(false, true)) {
            log.warn("{}仍在运行，跳过本次触发", name);
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(task.get());
        } catch (RuntimeException e) {
            log.error("{}失败", name, e);
            return Optional.empty();
        } finally {
            running.set(false);
        }
    }
}
