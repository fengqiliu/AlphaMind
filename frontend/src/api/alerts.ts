import api, { unwrap, unwrapOr } from "@/api/client";
import type { PriceAlert, PriceAlertCheckSummary } from "@/types/alerts";

export const getPriceAlerts = async (): Promise<PriceAlert[]> => {
  const { data } = await api.get("/investment-model/alerts");
  return unwrapOr<PriceAlert[], PriceAlert[]>(data, "价格提醒加载失败", []);
};

export const acknowledgePriceAlert = async (id: number): Promise<void> => {
  const { data } = await api.post(`/investment-model/alerts/${id}/ack`);
  unwrapOr(data, "标记已读失败", undefined);
};

export const checkPriceAlerts = async (): Promise<PriceAlertCheckSummary> => {
  const { data } = await api.post("/investment-model/alerts/check", null, { timeout: 120000 });
  return unwrap<PriceAlertCheckSummary>(data, "档位检查失败");
};
