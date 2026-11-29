package com.alphamind.model;

import java.time.ZoneId;

/**
 * A 股市场时区的唯一定义。交易日、收盘时间、定时任务与报告日期都按上海时区计算。
 *
 * <p>放在共享内核 {@code model} 包中，任何包都可以依赖它而不会产生包环。
 * {@link #ZONE_ID} 是编译期常量，可以直接用于 {@code @Scheduled(zone = MarketClock.ZONE_ID)}。
 * {@code ArchitectureRulesTest} 禁止在本类之外再写时区字面量。
 */
public final class MarketClock {

    public static final String ZONE_ID = "Asia/Shanghai";

    public static final ZoneId ZONE = ZoneId.of(ZONE_ID);

    private MarketClock() {
    }
}
