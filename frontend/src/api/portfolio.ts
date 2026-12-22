import api from "@/api/client";
import type {
  HealthAlert,
  PortfolioHealth,
  PortfolioProfile,
  PortfolioSnapshotPoint,
  RiskBudget,
  CashFlow,
} from "@/types/portfolio";

/** 尚未录入时返回 null。 */
export const getPortfolio = async (): Promise<PortfolioProfile | null> => {
  const { data } = await api.get("/portfolio");
  if (data.code === 404) return null;
  if (data.code !== 200 || !data.data) throw new Error(data.message || "持仓加载失败");
  return data.data;
};

export const savePortfolio = async (profile: PortfolioProfile): Promise<PortfolioProfile> => {
  const { data } = await api.put("/portfolio", profile);
  if (data.code !== 200 || !data.data) throw new Error(data.message || "持仓保存失败");
  return data.data;
};

export const computeRiskBudget = async (
  stockCode: string,
  plannedBuyAmount: number,
): Promise<RiskBudget> => {
  const { data } = await api.post(
    "/portfolio/risk-budget",
    { stockCode, plannedBuyAmount },
    { timeout: 120000 },
  );
  if (data.code !== 200 || !data.data) throw new Error(data.message || "组合推算失败");
  return data.data;
};

/** 尚未录入持仓时返回 null。 */
export const getPortfolioHealth = async (): Promise<PortfolioHealth | null> => {
  const { data } = await api.get("/portfolio/health", { timeout: 120000 });
  if (data.code === 404) return null;
  if (data.code !== 200 || !data.data) throw new Error(data.message || "持仓体检失败");
  return data.data;
};

/** 最近 days 天的每日快照，按日期升序；缺行情的日子没有记录。 */
export const getPortfolioSnapshots = async (days = 180): Promise<PortfolioSnapshotPoint[]> => {
  const { data } = await api.get("/portfolio/snapshots", { params: { days } });
  if (data.code !== 200 || !data.data) throw new Error(data.message || "净值快照加载失败");
  return data.data;
};

/** 资金进出记录，按日期升序。 */
export const getCashFlows = async (): Promise<CashFlow[]> => {
  const { data } = await api.get("/portfolio/cash-flows");
  if (data.code !== 200) throw new Error(data.message || "资金进出记录加载失败");
  return data.data ?? [];
};

export const addCashFlow = async (flow: { date: string; amount: number; note?: string }): Promise<CashFlow> => {
  const { data } = await api.post("/portfolio/cash-flows", flow);
  if (data.code !== 200 || !data.data) throw new Error(data.message || "资金进出记录保存失败");
  return data.data;
};

export const deleteCashFlow = async (id: number): Promise<void> => {
  const { data } = await api.delete(`/portfolio/cash-flows/${id}`);
  if (data.code !== 200) throw new Error(data.message || "删除失败");
};

/** 每日体检产生的未读提醒。 */
export const getHealthAlerts = async (): Promise<HealthAlert[]> => {
  const { data } = await api.get("/portfolio/health/alerts");
  if (data.code !== 200) throw new Error(data.message || "体检提醒加载失败");
  return data.data ?? [];
};

export const acknowledgeHealthAlert = async (id: number): Promise<void> => {
  const { data } = await api.post(`/portfolio/health/alerts/${id}/ack`);
  if (data.code !== 200) throw new Error(data.message || "标记已读失败");
};
