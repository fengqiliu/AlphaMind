import { readFileSync } from "node:fs";
import { resolve } from "node:path";

/**
 * GET /api/v1/investment-model 的 mock：原文配置文件 + 后端 RiskLimits 的工程阈值。
 * 阈值与后端常量一致；需要验证“页面跟随接口”的用例可以覆盖其中的值。
 */
export const model = {
  ...JSON.parse(
    readFileSync(
      resolve(__dirname, "../../backend/src/main/resources/investment/personal-model-v1.1.json"),
      "utf8",
    ),
  ),
  riskLimits: {
    growthTechPositionPct: 3,
    positionPct: 5,
    themePct: 20,
    cashFloorPct: 15,
    drawdownPct: 20,
    overheatedRsi: 70,
  },
};
