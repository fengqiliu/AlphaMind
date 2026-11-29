import api, { unwrap, unwrapOr } from "@/api/client";
import type { PerformanceSummary, SignalOutcome } from "@/types/ledger";

export const getSignalPerformance = async (): Promise<PerformanceSummary> => {
  const { data } = await api.get("/signals/performance");
  return unwrap<PerformanceSummary>(data, "信号表现加载失败");
};

export const getReportOutcomes = async (reportId: string): Promise<SignalOutcome[]> => {
  const { data } = await api.get(`/signals/outcomes/${encodeURIComponent(reportId)}`);
  return unwrapOr<SignalOutcome[], SignalOutcome[]>(data, "事后表现加载失败", []);
};
