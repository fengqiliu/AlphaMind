"use client";

import { useEffect, useState } from "react";
import { ArrowLeftRight, Loader2, Plus, Trash2 } from "lucide-react";
import { Button } from "@/components/common/Button";
import { addCashFlow, deleteCashFlow, getCashFlows } from "@/api/portfolio";
import type { CashFlow } from "@/types/portfolio";
import { shanghaiToday } from "@/utils";
import { inputStyle, labelStyle } from "./formControls";

const money = (value: number) => Math.abs(value).toLocaleString("zh-CN");

/**
 * 资金进出记录：组合回撤按单位净值计算，转入转出改变份额，不算涨跌。
 * 记录变化后调用 onChanged，让体检与净值曲线重新计算。
 */
export function CashFlowPanel({ onChanged }: { onChanged?: () => void }) {
  const [flows, setFlows] = useState<CashFlow[] | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [attempt, setAttempt] = useState(0);
  const [date, setDate] = useState(shanghaiToday);
  const [direction, setDirection] = useState<"in" | "out">("out");
  const [amount, setAmount] = useState("");
  const [note, setNote] = useState("");
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState<{ error: boolean; text: string } | null>(null);

  useEffect(() => {
    let cancelled = false;
    getCashFlows()
      .then((data) => {
        if (!cancelled) {
          setFlows(data);
          setLoadError(null);
        }
      })
      .catch(() => !cancelled && setLoadError("资金进出记录加载失败"));
    return () => {
      cancelled = true;
    };
  }, [attempt]);

  const submit = async () => {
    const value = Number(amount);
    if (!amount.trim() || !Number.isFinite(value) || value <= 0) {
      setMessage({ error: true, text: "请填写大于 0 的金额" });
      return;
    }
    setBusy(true);
    setMessage(null);
    try {
      const saved = await addCashFlow({
        date,
        amount: direction === "in" ? value : -value,
        note: note.trim() || undefined,
      });
      setFlows((current) =>
        [...(current ?? []), saved].sort((a, b) => a.flowDate.localeCompare(b.flowDate) || a.id - b.id),
      );
      setAmount("");
      setNote("");
      setMessage({ error: false, text: "已记录，回撤已按新记录重新计算" });
      onChanged?.();
    } catch (failure) {
      setMessage({ error: true, text: failure instanceof Error ? failure.message : "保存失败" });
    } finally {
      setBusy(false);
    }
  };

  const remove = async (flow: CashFlow) => {
    setBusy(true);
    setMessage(null);
    try {
      await deleteCashFlow(flow.id);
      setFlows((current) => (current ?? []).filter((item) => item.id !== flow.id));
      onChanged?.();
    } catch (failure) {
      setMessage({ error: true, text: failure instanceof Error ? failure.message : "删除失败" });
    } finally {
      setBusy(false);
    }
  };

  return (
    <details className="glass-card p-5 sm:p-6">
      <summary className="flex cursor-pointer flex-wrap items-center gap-2 text-sm font-semibold">
        <ArrowLeftRight className="size-4 text-[var(--accent)]" />
        资金进出
        {flows && flows.length > 0 && (
          <span className="text-xs font-normal text-[var(--text-muted)]">{flows.length} 笔</span>
        )}
      </summary>
      <p className="mt-4 text-xs leading-6 text-[var(--text-muted)]">
        往组合里转入或从组合取出资金时记一笔。回撤按单位净值计算：转入转出只改变份额，不算涨跌，所以取钱不会被当成亏损，加仓也不会掩盖之前的亏损。当天的进出视为发生在收盘快照之前；手填的历史高点视为早于所有记录。记错了删除后重记。
      </p>

      {loadError ? (
        <div role="alert" className="mt-4 flex flex-wrap items-center gap-3 text-xs text-[var(--bearish)]">
          {loadError}
          <Button type="button" variant="outline" size="sm" onClick={() => setAttempt((n) => n + 1)}>
            重试
          </Button>
        </div>
      ) : !flows ? (
        <p role="status" className="mt-4 text-xs text-[var(--text-muted)]">正在读取资金进出记录...</p>
      ) : (
        <div className="mt-4 space-y-4">
          {flows.length === 0 ? (
            <p className="text-xs text-[var(--text-muted)]">还没有记录。没有记录时，回撤按总资产计算。</p>
          ) : (
            <ul className="divide-y divide-[var(--border)] rounded-xl border border-[var(--border)]">
              {flows.map((flow) => (
                <li key={flow.id} className="flex flex-wrap items-center gap-x-4 gap-y-1 px-3 py-2 text-sm">
                  <span className="font-mono text-xs text-[var(--text-secondary)]">{flow.flowDate}</span>
                  <span className={`font-mono ${flow.amount > 0 ? "text-[var(--bullish)]" : "text-[var(--bearish)]"}`}>
                    {flow.amount > 0 ? "转入" : "转出"} {money(flow.amount)} 元
                  </span>
                  {flow.note && <span className="min-w-0 break-words text-xs text-[var(--text-muted)]">{flow.note}</span>}
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    className="ml-auto"
                    disabled={busy}
                    aria-label={`删除 ${flow.flowDate} ${flow.amount > 0 ? "转入" : "转出"} ${money(flow.amount)} 元的记录`}
                    onClick={() => void remove(flow)}
                  >
                    <Trash2 className="size-3.5" />
                  </Button>
                </li>
              ))}
            </ul>
          )}

          <div className="grid gap-3 sm:grid-cols-[9rem_7rem_9rem_1fr_auto] sm:items-end">
            <label className={labelStyle}>
              日期
              <input type="date" value={date} max={shanghaiToday()} onChange={(event) => setDate(event.target.value)}
                className={inputStyle} />
            </label>
            <label className={labelStyle}>
              方向
              <select value={direction} onChange={(event) => setDirection(event.target.value as "in" | "out")}
                className={inputStyle}>
                <option value="out">转出</option>
                <option value="in">转入</option>
              </select>
            </label>
            <label className={labelStyle}>
              金额（元）
              <input value={amount} inputMode="decimal" onChange={(event) => setAmount(event.target.value)}
                className={inputStyle} />
            </label>
            <label className={labelStyle}>
              备注（可选）
              <input value={note} maxLength={200} onChange={(event) => setNote(event.target.value)}
                className={inputStyle} />
            </label>
            <Button type="button" onClick={() => void submit()} disabled={busy}>
              {busy ? <Loader2 className="size-4 animate-spin" /> : <Plus className="size-4" />}
              记一笔
            </Button>
          </div>
          {message && (
            <p role={message.error ? "alert" : "status"}
              className={`text-xs ${message.error ? "text-[var(--bearish)]" : "text-[var(--text-secondary)]"}`}>
              {message.text}
            </p>
          )}
        </div>
      )}
    </details>
  );
}
