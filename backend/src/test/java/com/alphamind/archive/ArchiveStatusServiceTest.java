package com.alphamind.archive;

import com.alphamind.time.MarketTime;
import org.junit.jupiter.api.Test;

import java.time.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ArchiveStatusServiceTest {

    /** 2026-12-10 是周四。 */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);
    private static final Clock CLOCK = Clock.fixed(TODAY.atTime(10, 0).atZone(MarketTime.ZONE).toInstant(), MarketTime.ZONE);

    private final NewsArchiveRepository news = mock(NewsArchiveRepository.class);
    private final SentimentArchiveRepository sentiment = mock(SentimentArchiveRepository.class);

    private ArchiveStatusService service(String cron) {
        return new ArchiveStatusService(news, sentiment, () -> 72, cron, CLOCK);
    }

    private static ArchiveCoverageRow row(long rows, long stocks, long days, long recent, LocalDateTime first, LocalDateTime last) {
        return new ArchiveCoverageRow() {
            public long getRowCount() { return rows; }
            public long getStockCount() { return stocks; }
            public long getDayCount() { return days; }
            public long getRecentDayCount() { return recent; }
            public Long getFirstMillis() { return first == null ? null : first.atZone(MarketTime.ZONE).toInstant().toEpochMilli(); }
            public Long getLastMillis() { return last == null ? null : last.atZone(MarketTime.ZONE).toInstant().toEpochMilli(); }
        };
    }

    private static final ArchiveCoverageRow EMPTY = row(0, 0, 0, 0, null, null);

    @Test
    void queriesInMarketZoneWithWindowStartingTwentyNineDaysAgo() {
        when(news.coverage(any(), any())).thenReturn(EMPTY);
        when(sentiment.coverage(any(), any())).thenReturn(EMPTY);

        service("-").status();

        OffsetDateTime since = LocalDate.of(2026, 11, 11).atStartOfDay(MarketTime.ZONE).toOffsetDateTime();
        verify(news).coverage(eq(MarketTime.ZONE_ID), eq(since));
        verify(sentiment).coverage(eq(MarketTime.ZONE_ID), eq(since));
    }

    @Test
    void reportsCoverageInMarketTimeAndPoolSize() {
        when(news.coverage(any(), any())).thenReturn(
                row(1200, 70, 41, 20, LocalDateTime.of(2026, 10, 1, 15, 30), LocalDateTime.of(2026, 12, 9, 15, 31)));
        when(sentiment.coverage(any(), any())).thenReturn(EMPTY);

        ArchiveStatusService.Status status = service("0 30 15 * * MON-FRI").status();

        ArchiveStatusService.Coverage c = status.news();
        assertEquals(1200, c.rows());
        assertEquals(70, c.stocks());
        assertEquals(41, c.days());
        assertEquals(20, c.recentDays());
        assertEquals(LocalDateTime.of(2026, 12, 9, 15, 31), c.last().toLocalDateTime());
        assertEquals(ZoneOffset.ofHours(8), c.last().getOffset());
        assertEquals(0, c.missedWeekdays());
        assertFalse(c.stale());
        assertEquals(72, status.poolSize());
        assertEquals(ArchiveStatusService.RECENT_WINDOW_DAYS, status.recentWindowDays());
    }

    @Test
    void emptyArchiveIsNotStaleButHasNoDates() {
        when(news.coverage(any(), any())).thenReturn(EMPTY);
        when(sentiment.coverage(any(), any())).thenReturn(EMPTY);

        ArchiveStatusService.Coverage c = service("-").status().sentiment();

        assertEquals(0, c.rows());
        assertNull(c.first());
        assertNull(c.last());
        assertNull(c.missedWeekdays());
        assertFalse(c.stale());
    }

    @Test
    void staleAfterThreeMissedWeekdaysWeekendsNotCounted() {
        // 上周五（12-04）最后存档：之间缺 12-07、12-08、12-09 三个工作日。
        when(news.coverage(any(), any())).thenReturn(row(10, 1, 1, 1, null, LocalDateTime.of(2026, 12, 4, 15, 30)));
        // 周一（12-07）最后存档：只缺 12-08、12-09 两个工作日。
        when(sentiment.coverage(any(), any())).thenReturn(row(10, 1, 1, 1, null, LocalDateTime.of(2026, 12, 7, 15, 30)));

        ArchiveStatusService.Status status = service("-").status();

        assertEquals(3, status.news().missedWeekdays());
        assertTrue(status.news().stale());
        assertEquals(2, status.sentiment().missedWeekdays());
        assertFalse(status.sentiment().stale());
    }

    @Test
    void lastArchiveDateUsesShanghaiDayNotUtc() {
        // 上海 12-09 07:00 = UTC 12-08 23:00；按上海日算 12-09，与今天之间不缺工作日。
        when(news.coverage(any(), any())).thenReturn(row(1, 1, 1, 1, null, LocalDateTime.of(2026, 12, 9, 7, 0)));
        when(sentiment.coverage(any(), any())).thenReturn(EMPTY);

        assertEquals(0, service("-").status().news().missedWeekdays());
    }

    @Test
    void scheduledOnlyWhenCronIsSet() {
        when(news.coverage(any(), any())).thenReturn(EMPTY);
        when(sentiment.coverage(any(), any())).thenReturn(EMPTY);

        ArchiveStatusService.Status off = service("-").status();
        assertFalse(off.scheduled());
        assertNull(off.cron());
        assertFalse(service("  ").status().scheduled());
        assertFalse(service(null).status().scheduled());

        ArchiveStatusService.Status on = service(" 0 30 15 * * MON-FRI ").status();
        assertTrue(on.scheduled());
        assertEquals("0 30 15 * * MON-FRI", on.cron());
    }

    @Test
    void weekdaysBetweenExcludesBothEnds() {
        assertEquals(0, ArchiveStatusService.weekdaysBetween(TODAY, TODAY));
        assertEquals(0, ArchiveStatusService.weekdaysBetween(TODAY.minusDays(1), TODAY));
        // 周五 → 下周一：中间只有周末。
        assertEquals(0, ArchiveStatusService.weekdaysBetween(LocalDate.of(2026, 12, 4), LocalDate.of(2026, 12, 7)));
        // 周一 → 下周一：中间是周二到周五。
        assertEquals(4, ArchiveStatusService.weekdaysBetween(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 7)));
    }
}
