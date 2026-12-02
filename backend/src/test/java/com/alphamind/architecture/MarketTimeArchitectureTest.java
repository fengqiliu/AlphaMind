package com.alphamind.architecture;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 市场时区只有一个来源：{@code com.alphamind.time.MarketTime}。
 * 服务器在 UTC 时，各自取“今天”会让复核、提醒、快照和周标签在上海凌晨 0–8 点错到前一天。
 */
class MarketTimeArchitectureTest {
    private static final String CANONICAL = "com/alphamind/time/MarketTime.java";

    @Test
    void marketZoneIsDefinedOnlyInMarketTime() {
        List<String> violations = SourceScan.mainSources()
                .filter(source -> !source.path().endsWith(CANONICAL))
                .flatMap(source -> source.linesMatching(Pattern.compile("\"Asia/Shanghai\"")))
                .toList();
        assertEquals(List.of(), violations, "请改用 MarketTime.ZONE / MarketTime.ZONE_ID");
    }

    @Test
    void calendarDatesAreNeverTakenFromTheServerZone() {
        List<String> violations = SourceScan.mainSources()
                .filter(source -> !source.path().endsWith(CANONICAL))
                .flatMap(source -> source.linesMatching(
                        Pattern.compile("LocalDate\\.now\\(\\s*\\)|LocalDate\\.now\\(\\s*ZoneId\\.systemDefault\\(\\)\\s*\\)")))
                .toList();
        assertEquals(List.of(), violations, "请改用 MarketTime.today() 或 MarketTime.today(clock)");
    }

    /** time 包是叶子包：任何包都可以依赖它，它不依赖项目内任何包，避免引入新的包循环。 */
    @Test
    void timePackageDependsOnNothingInTheProject() {
        List<String> violations = SourceScan.mainSources()
                .filter(source -> source.path().startsWith(SourceScan.MAIN.resolve("com/alphamind/time")))
                .filter(source -> source.imports("com.alphamind."))
                .map(source -> source.path().toString())
                .toList();
        assertEquals(List.of(), violations);
    }
}
