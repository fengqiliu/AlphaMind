/** 一张存档表的覆盖情况；时间是带 +08:00 偏移的上海时间。 */
export interface ArchiveCoverage {
  rows: number;
  stocks: number;
  days: number;
  recentDays: number;
  first: string | null;
  last: string | null;
  /** 最后一次存档日与今天之间（两端都不算）的工作日数；没有存档时为 null。 */
  missedWeekdays: number | null;
  stale: boolean;
}

export interface ArchiveStatus {
  news: ArchiveCoverage;
  sentiment: ArchiveCoverage;
  /** 是否设置了 ALPHAMIND_ARCHIVE_CRON。 */
  scheduled: boolean;
  cron: string | null;
  poolSize: number;
  recentWindowDays: number;
}
