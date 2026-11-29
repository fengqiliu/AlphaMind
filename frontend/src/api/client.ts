import axios from "axios";
import type {
  StockSearchResult,
  StockNews,
  WeeklyStockRecommendation,
  WatchlistItem,
  AnalysisReport,
} from "@/types";

const api = axios.create({
  baseURL: process.env.NEXT_PUBLIC_API_BASE_URL || "/api/v1",
  timeout: 60000,
});

// 后端配置 ALPHAMIND_API_TOKEN 后启用令牌门禁；未配置时两者都留空，行为不变
const apiToken = process.env.NEXT_PUBLIC_API_TOKEN;
if (apiToken) {
  api.defaults.headers.common["X-API-Token"] = apiToken;
}

/**
 * 为 SSE 端点附加令牌查询参数。EventSource 无法自定义请求头，
 * 后端令牌门禁同时接受 ?token=（仅公网部署配置令牌后需要）。
 */
export const withApiToken = (url: string): string => {
  if (!apiToken) return url;
  return url + (url.includes("?") ? "&" : "?") + `token=${encodeURIComponent(apiToken)}`;
};

/**
 * 后端出错时仍返回 HTTP 200，错误码放在信封的 code 中，所以每个请求都要先拆信封。
 * 下面三个函数是拆包的唯一实现；新的 API 函数请按语义选用其一，不要再手写 code 判断。
 */
export interface ApiEnvelope<T> {
  code: number;
  message?: string;
  data?: T | null;
}

/** code 为 200 且带数据时返回数据，否则抛出后端提示（缺失时用 fallbackMessage）。 */
export function unwrap<T>(body: ApiEnvelope<T>, fallbackMessage: string): T {
  if (body.code !== 200 || !body.data)
    throw new Error(body.message || fallbackMessage);
  return body.data;
}

/** code 为 200 即成功；没有数据时返回 fallback（列表传 []，无返回值的操作传 undefined）。 */
export function unwrapOr<T, F>(
  body: ApiEnvelope<T>,
  fallbackMessage: string,
  fallback: F,
): T | F {
  if (body.code !== 200) throw new Error(body.message || fallbackMessage);
  return body.data ?? fallback;
}

/** code 为 404 表示"尚未录入"，返回 null；其余同 {@link unwrap}。 */
export function unwrapOptional<T>(
  body: ApiEnvelope<T>,
  fallbackMessage: string,
): T | null {
  if (body.code === 404) return null;
  return unwrap(body, fallbackMessage);
}

export const searchStocks = async (
  keyword: string,
): Promise<StockSearchResult[]> => {
  const { data } = await api.get(
    `/stocks/search?query=${encodeURIComponent(keyword)}`,
  );
  return data.data;
};

export const getWatchlist = async (): Promise<WatchlistItem[]> => {
  const { data } = await api.get("/stocks/watchlist");
  return data.data;
};

export const getWeeklyValuePicks = async (): Promise<
  WeeklyStockRecommendation[]
> => {
  const { data } = await api.get("/stocks/recommendations/weekly");
  return data.data;
};

// 新闻源与缓存都不可用时后端返回 503，这里转成异常由调用方显式处理
export const getStockNews = async (stockCode: string): Promise<StockNews> => {
  const { data } = await api.get(
    `/stocks/${encodeURIComponent(stockCode)}/news`,
  );
  return unwrap<StockNews>(data, "新闻源暂不可用");
};

export const addToWatchlist = async (stockCode: string): Promise<void> => {
  await api.post(`/stocks/watchlist/${encodeURIComponent(stockCode)}`);
};

export const removeFromWatchlist = async (stockCode: string): Promise<void> => {
  await api.delete(`/stocks/watchlist/${encodeURIComponent(stockCode)}`);
};

export const getAnalysisReport = async (
  reportId: string,
): Promise<AnalysisReport> => {
  const { data } = await api.get(`/analysis/${encodeURIComponent(reportId)}`);
  return unwrap<AnalysisReport>(data, "报告加载失败");
};

export const getAnalysisHistory = async (
  stockCode?: string,
  limit = 20,
): Promise<AnalysisReport[]> => {
  const params = new URLSearchParams();
  if (stockCode) params.append("stockCode", stockCode);
  params.append("limit", limit.toString());
  const { data } = await api.get(`/analysis/history?${params}`);
  return data.data;
};

export const createChatSession = async (
  stockCode: string,
  stockName?: string,
): Promise<string> => {
  const params = new URLSearchParams({ stockCode });
  if (stockName) params.append("stockName", stockName);
  const { data } = await api.post(`/chat/session?${params}`);
  return data.data.sessionId;
};

export const clearChatSession = async (sessionId: string): Promise<void> => {
  await api.delete(`/chat/session/${encodeURIComponent(sessionId)}`);
};

export default api;
