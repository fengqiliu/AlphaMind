"use client";

import { useEffect, useState } from "react";
import { getArchiveStatus } from "@/api/archive";
import type { ArchiveCoverage, ArchiveStatus } from "@/types/archive";
import { Button } from "@/components/common/Button";

/** 后端返回带 +08:00 偏移的上海时间，直接截取，不经浏览器时区换算。 */
const marketMinute = (value: string) => value.slice(0, 16).replace("T", " ");

function CoverageBlock({ title, coverage, poolSize, windowDays, showPool }: {
  title: string;
  coverage: ArchiveCoverage;
  poolSize: number;
  windowDays: number;
  showPool: boolean;
}) {
  return (
    <div className="min-w-0 rounded-xl border border-[var(--border)] p-4">
      <h3 className="text-sm font-semibold">{title}</h3>
      {coverage.rows === 0 || !coverage.first || !coverage.last ? (
        <p className="mt-2 text-sm text-[var(--text-muted)]">还没有存档</p>
      ) : (
        <dl className="mt-2 grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 text-sm">
          <dt className="text-[var(--text-muted)]">覆盖</dt>
          <dd>
            {coverage.days} 天（近 {windowDays} 天里 {coverage.recentDays} 天）
          </dd>
          <dt className="text-[var(--text-muted)]">标的</dt>
          <dd>{showPool ? `${coverage.stocks} / ${poolSize} 只` : `${coverage.stocks} 只`}</dd>
          <dt className="text-[var(--text-muted)]">记录</dt>
          <dd>{coverage.rows} 条</dd>
          <dt className="text-[var(--text-muted)]">时间</dt>
          <dd className="break-words font-mono text-xs leading-5">
            {marketMinute(coverage.first)} 至 {marketMinute(coverage.last)}
          </dd>
        </dl>
      )}
    </div>
  );
}

/** 新闻与舆情存档的积累情况：说明舆情回测所需数据是否真的在积累，不给“够用”的门槛。 */
export function ArchiveStatusCard() {
  const [status, setStatus] = useState<ArchiveStatus | null>(null);
  const [error, setError] = useState(false);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let cancelled = false;
    getArchiveStatus()
      .then((data) => {
        if (!cancelled) {
          setStatus(data);
          setError(false);
        }
      })
      .catch(() => !cancelled && setError(true));
    return () => {
      cancelled = true;
    };
  }, [attempt]);

  const stale = status
    ? ([
        ["新闻存档", status.news],
        ["舆情存档", status.sentiment],
      ] as const).filter(([, c]) => c.stale)
    : [];

  return (
    <section aria-labelledby="archive-status-title" className="glass-card p-4 sm:p-5">
      <h2 id="archive-status-title" className="text-base font-semibold">
        数据积累
      </h2>
      <p className="mt-1 text-xs leading-5 text-[var(--text-muted)]">
        舆情分的时间对齐回测只能使用当时实际存下的新闻与舆情输入，需要积累数月。这里只报告已经积累了多少，不判断是否够用。
      </p>

      {error && (
        <div role="alert" className="mt-3 flex flex-wrap items-center gap-3 text-sm text-[var(--bearish)]">
          存档状态加载失败
          <Button variant="outline" size="sm" onClick={() => setAttempt((v) => v + 1)}>
            重试
          </Button>
        </div>
      )}
      {!status && !error && <p className="mt-3 text-sm text-[var(--text-muted)]">正在读取存档状态…</p>}

      {status && (
        <>
          {!status.scheduled && (
            <p className="mt-3 rounded-lg bg-[var(--neutral-glow)] p-3 text-sm leading-6 text-[var(--neutral)]">
              定时存档未启用：新闻只在手动分析某只股票时才会存下。设置 <code className="font-mono">ALPHAMIND_ARCHIVE_CRON</code>
              （例如 <code className="font-mono">0 30 15 * * MON-FRI</code>）后，每次触发会抓取整个股票池的新闻。
            </p>
          )}
          {status.scheduled && status.cron && (
            <p className="mt-3 text-xs text-[var(--text-secondary)]">
              定时存档已启用：<code className="font-mono">{status.cron}</code>（上海时间）
            </p>
          )}
          {stale.map(([label, c]) => (
            <p key={label} role="status" className="mt-2 text-sm text-[var(--bearish)]">
              {label}在最后一次之后已有 {c.missedWeekdays} 个工作日没有新记录，可能已中断（节假日休市也会出现这种情况）。
            </p>
          ))}
          <div className="mt-4 grid gap-3 sm:grid-cols-2">
            <CoverageBlock title="新闻存档" coverage={status.news} poolSize={status.poolSize}
              windowDays={status.recentWindowDays} showPool />
            <CoverageBlock title="舆情存档" coverage={status.sentiment} poolSize={status.poolSize}
              windowDays={status.recentWindowDays} showPool={false} />
          </div>
          <p className="mt-3 text-xs text-[var(--text-muted)]">
            舆情存档来自每次个股分析，定时存档只抓新闻，不计算舆情。
          </p>
        </>
      )}
    </section>
  );
}
