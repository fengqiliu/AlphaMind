import { useEffect, useState } from "react";
import { isAxiosError } from "axios";
import { FUNDAMENTALS_UNAVAILABLE, getFundamentals } from "@/api/investmentModel";
import type { Fundamentals } from "@/types/investment";

/**
 * 读取个人模型标的的自动财报/估值快照。结果连同所属代码一起保存，
 * 切换标的后旧结果自动失效，避免在 effect 内同步重置状态。
 */
export function useFundamentals(assetCode: string | undefined) {
  const [result, setResult] = useState<{
    code: string;
    data: Fundamentals | null;
    message: string | null;
  } | null>(null);

  useEffect(() => {
    if (!assetCode) return;
    let cancelled = false;
    getFundamentals(assetCode)
      .then((fundamentals) => {
        if (!cancelled) setResult({ code: assetCode, data: fundamentals, message: null });
      })
      .catch((caught) => {
        if (cancelled) return;
        // 业务错误（含代码不匹配）带后端提示；网络错误取响应体里的提示
        const message = isAxiosError(caught)
          ? caught.response?.data?.message
          : caught instanceof Error
            ? caught.message
            : null;
        setResult({
          code: assetCode,
          data: null,
          message: message || FUNDAMENTALS_UNAVAILABLE,
        });
      });
    return () => {
      cancelled = true;
    };
  }, [assetCode]);

  const current = result?.code === assetCode ? result : null;
  return {
    fundamentals: current?.data ?? null,
    message: current?.message ?? null,
    loading: Boolean(assetCode) && !current,
  };
}
