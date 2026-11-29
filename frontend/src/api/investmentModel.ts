import api, { unwrap } from "@/api/client";
import type { AnalysisReport } from "@/types";
import type {
  Fundamentals,
  PersonalModelDefinition,
  PersonalModelReview,
  PersonalReviewDraft,
} from "@/types/investment";

/** 自动财报/估值不可用时的统一提示。 */
export const FUNDAMENTALS_UNAVAILABLE = "财报/估值数据暂不可用，请手工填写证据";

export const getInvestmentModel = async (): Promise<PersonalModelDefinition> => {
  const { data } = await api.get("/investment-model");
  return unwrap<PersonalModelDefinition>(data, "模型加载失败");
};

/** 以该标的最近一次有来源的个人模型报告为底稿；业务错误抛出后端提示。 */
export const getLatestReviewDraft = async (
  stockCode: string,
): Promise<PersonalReviewDraft> => {
  const { data } = await api.get(
    `/investment-model/reviews/${encodeURIComponent(stockCode)}/latest`,
  );
  return unwrap<PersonalReviewDraft>(data, "载入历史复核失败，请稍后重试");
};

/** 确定性复核，不调用 LLM；返回的报告必须带 personalModel。 */
export const analyzePersonalModel = async (
  stockCode: string,
  review: PersonalModelReview,
): Promise<AnalysisReport> => {
  const { data } = await api.post(
    "/investment-model/analyze",
    { stockCode, review },
    { timeout: 150000 },
  );
  const report = unwrap<AnalysisReport>(data, "模型复核失败");
  if (!report.personalModel) throw new Error(data.message || "模型复核失败");
  return report;
};

/** 返回的快照必须属于所请求的标的，否则视为不可用。 */
export const getFundamentals = async (stockCode: string): Promise<Fundamentals> => {
  const { data } = await api.get(
    `/investment-model/fundamentals/${encodeURIComponent(stockCode)}`,
  );
  const fundamentals = unwrap<Fundamentals>(data, FUNDAMENTALS_UNAVAILABLE);
  if (fundamentals.stockCode !== stockCode)
    throw new Error(data.message || FUNDAMENTALS_UNAVAILABLE);
  return fundamentals;
};
