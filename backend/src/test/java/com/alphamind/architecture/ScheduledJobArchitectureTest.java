package com.alphamind.architecture;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 定时任务统一用 {@code config.SingleFlight} 做“同一时刻只跑一轮 + 出错不外抛”。
 * 曾有 5 个任务各自手写 AtomicBoolean 模板，日志与异常处理逐渐不一致。
 */
class ScheduledJobArchitectureTest {
    @Test
    void scheduledJobsUseSingleFlightInsteadOfHandRolledLocks() {
        List<String> violations = SourceScan.mainSources()
                .filter(source -> source.lines().stream().anyMatch(line -> line.contains("@Scheduled(")))
                .filter(source -> source.lines().stream().anyMatch(line -> line.contains("AtomicBoolean")))
                .map(source -> source.path().toString())
                .toList();
        assertEquals(List.of(), violations, "请改用 SingleFlight");
    }

    @Test
    void scheduledJobsUseTheMarketZone() {
        List<String> violations = SourceScan.mainSources()
                .flatMap(source -> source.linesMatching(java.util.regex.Pattern.compile("@Scheduled\\(cron")))
                .filter(line -> !line.contains("zone = MarketTime.ZONE_ID"))
                .toList();
        assertEquals(List.of(), violations, "定时任务必须按上海时区触发");
    }
}
