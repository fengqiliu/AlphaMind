package com.alphamind.archive;

/** 一张存档表的覆盖统计（原生查询投影）；表为空时时间字段为 null。 */
public interface ArchiveCoverageRow {
    long getRowCount();

    long getStockCount();

    /** 有存档的上海自然日数。 */
    long getDayCount();

    /** 统计窗口（含今天在内的最近若干天）里有存档的上海自然日数。 */
    long getRecentDayCount();

    Long getFirstMillis();

    Long getLastMillis();
}
