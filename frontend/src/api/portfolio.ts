import api, { unwrap, unwrapOptional, unwrapOr } from "@/api/client";
import type {
  HealthAlert,
  PortfolioHealth,
  PortfolioProfile,
  PortfolioSnapshotPoint,
  RiskBudget,
} from "@/types/portfolio";

/** 尚未录入时返回 null。 */
export const getPortfolio = async (): Promise<PortfolioProfile | null> => {
  const { data } = await api.get("/portfolio");
  return unwrapOptional<PortfolioProfile>(data, "持仓加载失败");
};

export const savePortfolio = async (profile: PortfolioProfile): Promise<PortfolioProfile> => {
  const { data } = await api.put("/portfolio", profile);
  return unwrap<PortfolioProfile>(data, "持仓保存失败");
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
  return unwrap<RiskBudget>(data, "组合推算失败");
};

/** 尚未录入持仓时返回 null。 */
export const getPortfolioHealth = async (): Promise<PortfolioHealth | null> => {
  const { data } = await api.get("/portfolio/health", { timeout: 120000 });
  return unwrapOptional<PortfolioHealth>(data, "持仓体检失败");
};

/** 最近 days 天的每日快照，按日期升序；缺行情的日子没有记录。 */
export const getPortfolioSnapshots = async (days = 180): Promise<PortfolioSnapshotPoint[]> => {
  const { data } = await api.get("/portfolio/snapshots", { params: { days } });
  return unwrap<PortfolioSnapshotPoint[]>(data, "净值快照加载失败");
};

/** 每日体检产生的未读提醒。 */
export const getHealthAlerts = async (): Promise<HealthAlert[]> => {
  const { data } = await api.get("/portfolio/health/alerts");
  return unwrapOr<HealthAlert[], HealthAlert[]>(data, "体检提醒加载失败", []);
};

export const acknowledgeHealthAlert = async (id: number): Promise<void> => {
  const { data } = await api.post(`/portfolio/health/alerts/${id}/ack`);
  unwrapOr(data, "标记已读失败", undefined);
};
