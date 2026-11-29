import type { AnalysisReport } from "@/types";
import { SignalType } from "@/types";

/** 交易信号的中文标签，界面与导出共用。 */
export function signalLabel(signal: SignalType): string {
  if (signal === SignalType.BUY) return "买入";
  if (signal === SignalType.SELL) return "卖出";
  return "持有";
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
