package com.alphamind.time;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * A 股交易日历时区的唯一来源。所有“今天”“交易日”“定时任务触发时刻”都按上海时区判断，
 * 不随服务器时区变化（Docker 镜像默认 UTC）。
 *
 * <p>不要在别处写 {@code ZoneId.of("Asia/Shanghai")} 或无参的 {@code LocalDate.now()}；
 * {@code MarketTimeArchitectureTest} 会拦截。
 */
public final class MarketTime {
    /** 供 {@code @Scheduled(zone = ...)} 等只接受编译期常量的地方使用。 */
    public static final String ZONE_ID = "Asia/Shanghai";
    public static final ZoneId ZONE = ZoneId.of(ZONE_ID);

    private MarketTime() {}

    /** 上海时区的今天。 */
    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }

    /** 按给定时钟取上海时区的今天；时钟自身的时区被忽略，便于测试注入任意时刻。 */
    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(ZONE));
    }
}
