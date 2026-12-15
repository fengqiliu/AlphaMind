package com.alphamind.archive;

import com.alphamind.service.StockCatalog;
import com.alphamind.time.MarketTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.*;
import java.util.function.IntSupplier;

/**
 * 新闻与舆情存档的积累情况，只读。用来判断舆情回测所需的数据是否真的在积累，
 * 不给出“够用”的门槛：需要多少样本取决于回测设计，这里只报告实际数字。
 */
@Service
public class ArchiveStatusService {

    /** “最近”统计窗口，含今天在内的自然日数。 */
    public static final int RECENT_WINDOW_DAYS = 30;
    /** 最后一次存档之后完整错过这么多个工作日，提示存档可能已中断（节假日也会触发，故只作提示）。 */
    public static final int STALE_WEEKDAYS = 3;
    static final String DISABLED_CRON = "-";

    /**
     * @param missedWeekdays 最后一次存档日与今天之间（两端都不算）的工作日数；没有存档时为 null
     */
    public record Coverage(long rows, long stocks, long days, long recentDays,
                           OffsetDateTime first, OffsetDateTime last, Integer missedWeekdays, boolean stale) {}

    public record Status(Coverage news, Coverage sentiment, boolean scheduled, String cron,
                         int poolSize, int recentWindowDays) {}

    private final NewsArchiveRepository news;
    private final SentimentArchiveRepository sentiment;
    private final IntSupplier poolSize;
    private final String cron;
    private final Clock clock;

    @Autowired
    public ArchiveStatusService(NewsArchiveRepository news, SentimentArchiveRepository sentiment, StockCatalog catalog,
                                @Value("${alphamind.archive.cron:-}") String cron) {
        this(news, sentiment, () -> catalog.all().size(), cron, Clock.system(MarketTime.ZONE));
    }

    ArchiveStatusService(NewsArchiveRepository news, SentimentArchiveRepository sentiment, IntSupplier poolSize,
                         String cron, Clock clock) {
        this.news = news;
        this.sentiment = sentiment;
        this.poolSize = poolSize;
        this.cron = cron == null ? DISABLED_CRON : cron.trim();
        this.clock = clock;
    }

    public Status status() {
        LocalDate today = MarketTime.today(clock);
        OffsetDateTime since = today.minusDays(RECENT_WINDOW_DAYS - 1L).atStartOfDay(MarketTime.ZONE).toOffsetDateTime();
        boolean scheduled = !cron.isEmpty() && !DISABLED_CRON.equals(cron);
        return new Status(
                coverage(news.coverage(MarketTime.ZONE_ID, since), today),
                coverage(sentiment.coverage(MarketTime.ZONE_ID, since), today),
                scheduled, scheduled ? cron : null, poolSize.getAsInt(), RECENT_WINDOW_DAYS);
    }

    static Coverage coverage(ArchiveCoverageRow row, LocalDate today) {
        OffsetDateTime first = toMarketTime(row.getFirstMillis());
        OffsetDateTime last = toMarketTime(row.getLastMillis());
        Integer missed = last == null ? null : weekdaysBetween(last.toLocalDate(), today);
        return new Coverage(row.getRowCount(), row.getStockCount(), row.getDayCount(), row.getRecentDayCount(),
                first, last, missed, missed != null && missed >= STALE_WEEKDAYS);
    }

    /** {@code from} 与 {@code to} 之间（两端都不算）的周一至周五天数。 */
    static int weekdaysBetween(LocalDate from, LocalDate to) {
        int count = 0;
        for (LocalDate d = from.plusDays(1); d.isBefore(to); d = d.plusDays(1)) {
            DayOfWeek day = d.getDayOfWeek();
            if (day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY) count++;
        }
        return count;
    }

    private static OffsetDateTime toMarketTime(Long millis) {
        return millis == null ? null : Instant.ofEpochMilli(millis).atZone(MarketTime.ZONE).toOffsetDateTime();
    }
}
