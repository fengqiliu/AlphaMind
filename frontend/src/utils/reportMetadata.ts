import type { AnalysisReport } from "@/types";
import { SignalType } from "@/types";

/** 交易信号的中文标签，界面与导出共用。直接查表时未知值为 undefined，不会冒充某个信号。 */
export const SIGNAL_LABELS: Record<SignalType, string> = {
  [SignalType.BUY]: "买入",
  [SignalType.SELL]: "卖出",
  [SignalType.HOLD]: "持有",
};

/** 导出与固定类型的配置使用：BUY/SELL 之外一律显示为持有（沿用导出的既有行为）。 */
export function signalLabel(signal: SignalType): string {
  if (signal === SignalType.BUY || signal === SignalType.SELL) return SIGNAL_LABELS[signal];
  return SIGNAL_LABELS[SignalType.HOLD];
}

export function strategyLabel(strategy: AnalysisReport["strategy"]): string {
  switch (strategy?.toLowerCase()) {
    case "conservative":
      return "保守策略";
    case "balanced":
      return "平衡策略";
    case "aggressive":
      return "激进策略";
    default:
      return "策略未记录";
  }
}

export function modeLabel(mode: AnalysisReport["mode"]): string {
  switch (mode?.toLowerCase()) {
    case "pipeline":
      return "流水线模式";
    case "debate":
      return "辩论模式";
    default:
      return "模式未记录";
  }
}
