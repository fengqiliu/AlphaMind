import { model } from "./model-fixture";
import { test, expect, type Page } from "@playwright/test";

/**
 * “我的投资模型”页上的组合与提醒面板：价格提醒、持仓体检（含每日体检提醒）、净值曲线、
 * 我的持仓与按持仓推算。全部接口均为 mock，数据为测试用虚构值，不代表真实持仓或投资结论。
 */

const priceAlert = {
  id: 1,
  stockCode: "600036",
  stockName: "招商银行",
  fromZone: "ABOVE_FIRST",
  toZone: "TIER_1",
  price: 38.2,
  quotedAt: "2026-11-20T10:00:00+08:00",
  modelVersion: model.version,
  triggeredAt: "2026-11-20T10:00:00+08:00",
  acknowledgedAt: null,
};

const health = {
  totalValue: 100000,
  findings: [
    {
      kind: "POSITION_LIMIT",
      stockCode: "600036",
      name: "招商银行",
      message: "单标的权重 6.2% 超过控制线 5%：复核仓位",
      value: 6.2,
      limit: 5,
    },
    {
      kind: "POSITION_LIMIT",
      stockCode: "600519",
      name: "贵州茅台",
      message: "单标的权重 8% 超过控制线 5%：复核仓位",
      value: 8,
      limit: 5,
    },
    {
      kind: "REVIEW_EXPIRING",
      stockCode: "601138",
      name: "工业富联",
      message: "复核证据将于 2026-11-23 过期，还剩 3 天：建议提前复核",
      value: 3,
      limit: 7,
    },
  ],
  unavailable: [],
  unavailableCodes: [],
  checkedAt: "2026-11-20T15:40:00+08:00",
};

const healthAlerts = [
  {
    id: 7,
    kind: "THEME_LIMIT",
    stockCode: null,
    name: "AI/电子链",
    message:
      "模型主题“AI/电子链”合计 26.4% 超过 20%：复核主题内各持仓的仓位与相关性，合并考虑工业富联、立讯精密、长电科技等同链条敞口",
    value: 26.4,
    limitValue: 20,
    triggeredAt: "2026-11-20T15:40:00+08:00",
    acknowledgedAt: null,
  },
  {
    id: 8,
    kind: "POSITION_LIMIT",
    stockCode: "600036",
    name: "招商银行",
    message: "单标的权重 6.2% 超过控制线 5%：复核仓位",
    value: 6.2,
    limitValue: 5,
    triggeredAt: "2026-11-20T15:40:00+08:00",
    acknowledgedAt: null,
  },
];

const snapshots = [
  { date: "2026-11-02", totalValue: 100000, nav: 1, cashRatioPct: 20, holdingsCount: 3, drawdownPct: 0 },
  { date: "2026-11-03", totalValue: 98000, nav: 0.98, cashRatioPct: 20.4, holdingsCount: 3, drawdownPct: 2 },
  // 11-03 → 11-10 相隔 7 天，中间缺记录，应以虚线连接
  { date: "2026-11-10", totalValue: 102000, nav: 1.02, cashRatioPct: 19.6, holdingsCount: 3, drawdownPct: 0 },
  { date: "2026-11-11", totalValue: 99960, nav: 0.9996, cashRatioPct: 20, holdingsCount: 3, drawdownPct: 2 },
];

const profile = {
  holdings: [
    { stockCode: "600036", name: "招商银行", theme: "银行", shares: 1500, manualValue: null },
    { stockCode: null, name: "某短债基金", theme: "债券", shares: null, manualValue: 20000 },
  ],
  cash: 20000,
  lowVolatility: 0,
  peakValue: 105000,
  updatedAt: "2026-11-19T20:00:00+08:00",
};

const riskBudget = {
  stockCode: "600036",
  theme: "银行",
  plannedBuyAmount: 2000,
  complete: true,
  totalValue: 100000,
  projectedPositionPct: 4.8,
  projectedThemePct: 4.8,
  cashAfterTradePct: 18,
  portfolioDrawdownPct: 4.76,
  peakValue: 105000,
  valuations: [
    { stockCode: "600036", name: "招商银行", theme: "银行", shares: 1500, price: 38.2, marketValue: 57300, source: "LIVE" },
    { stockCode: null, name: "某短债基金", theme: "债券", shares: null, price: null, marketValue: 20000, source: "手工市值" },
  ],
  problems: [],
  computedAt: "2026-11-20T10:05:00+08:00",
};

const ok = (data: unknown) => ({ json: { code: 200, data } });

/** 注册全部面板接口；各用例可在之后再注册同名路由覆盖（后注册的优先）。 */
async function mockPanels(page: Page) {
  const calls = {
    health: 0,
    snapshots: 0,
    priceAck: [] as string[],
    healthAck: [] as string[],
    saved: 0,
    cashFlowPosts: [] as unknown[],
    cashFlowDeletes: [] as string[],
  };
  await page.route("**/api/v1/investment-model", (route) => route.fulfill(ok(model)));
  await page.route("**/api/v1/investment-model/alerts", (route) => route.fulfill(ok([priceAlert])));
  await page.route("**/api/v1/investment-model/alerts/*/ack", (route) => {
    calls.priceAck.push(route.request().url());
    return route.fulfill(ok({ ...priceAlert, acknowledgedAt: "2026-11-20T11:00:00+08:00" }));
  });
  await page.route("**/api/v1/portfolio/health", (route) => {
    calls.health++;
    return route.fulfill(ok(health));
  });
  await page.route("**/api/v1/portfolio/health/alerts", (route) => route.fulfill(ok(healthAlerts)));
  await page.route("**/api/v1/portfolio/health/alerts/*/ack", (route) => {
    calls.healthAck.push(route.request().url());
    return route.fulfill(ok({}));
  });
  await page.route("**/api/v1/portfolio/snapshots*", (route) => {
    calls.snapshots++;
    return route.fulfill(ok(snapshots));
  });
  await page.route("**/api/v1/portfolio/cash-flows", (route) => {
    if (route.request().method() === "POST") {
      const body = route.request().postDataJSON();
      calls.cashFlowPosts.push(body);
      return route.fulfill(
        ok({ id: 31, flowDate: body.date, amount: body.amount, note: body.note ?? null, createdAt: "2026-11-20T12:00:00+08:00" }),
      );
    }
    return route.fulfill(ok([]));
  });
  await page.route("**/api/v1/portfolio/cash-flows/*", (route) => {
    calls.cashFlowDeletes.push(route.request().url());
    return route.fulfill(ok(null));
  });
  await page.route("**/api/v1/portfolio", (route) => {
    if (route.request().method() === "PUT") {
      calls.saved++;
      return route.fulfill(ok({ ...route.request().postDataJSON(), updatedAt: "2026-11-20T12:00:00+08:00" }));
    }
    return route.fulfill(ok(profile));
  });
  await page.route("**/api/v1/portfolio/risk-budget", (route) => route.fulfill(ok(riskBudget)));
  return calls;
}

const region = (page: Page, name: RegExp) => page.getByRole("region", { name });

test("价格提醒：去复核切换到提醒标的，已读后从列表移除", async ({ page }) => {
  const calls = await mockPanels(page);
  await page.goto("/investment-model?stock=002352");
  const panel = region(page, /价格提醒/);
  await expect(panel.getByText("1 条未读")).toBeVisible();
  // 说明文字里也有“首档之上”，所以按提醒行的完整档位变化匹配。
  await expect(panel.getByText(/首档之上 → 第 1 档/)).toBeVisible();

  await panel.getByRole("button", { name: "去复核" }).click();
  await expect(page.getByRole("combobox", { name: "观察标的" })).toHaveValue("600036");

  await panel.getByRole("button", { name: "将 招商银行 的提醒标为已读" }).click();
  await expect(panel.getByText("暂无未读提醒。")).toBeVisible();
  expect(calls.priceAck).toEqual([expect.stringContaining("/investment-model/alerts/1/ack")]);
});

test("持仓体检：越线项可去复核，模型外标的不给复核入口，即将过期为提前提示", async ({ page }) => {
  await mockPanels(page);
  await page.goto("/investment-model");
  const panel = region(page, /持仓体检/);
  await expect(panel.getByText("3 项需复核")).toBeVisible();
  await expect(panel.getByRole("listitem").filter({ hasText: "贵州茅台" })).toBeVisible();
  await expect(panel.getByText("证据即将过期")).toBeVisible();
  await expect(panel.getByText("总资产 100,000 元")).toBeVisible();

  const findings = panel.getByRole("listitem").filter({ hasText: "复核仓位" });
  await expect(findings.filter({ hasText: "贵州茅台" }).getByRole("button", { name: "去复核" })).toHaveCount(0);
  await findings.filter({ hasText: "招商银行" }).last().getByRole("button", { name: "去复核" }).click();
  await expect(page.getByRole("combobox", { name: "观察标的" })).toHaveValue("600036");
});

test("每日体检新提醒：逐条已读，全部已读后区块消失", async ({ page }) => {
  const calls = await mockPanels(page);
  await page.goto("/investment-model");
  const panel = region(page, /持仓体检/);
  await expect(panel.getByText("每日体检新提醒")).toBeVisible();
  await expect(panel.getByText("2 条未读")).toBeVisible();
  // 主题项没有标的代码，不显示去复核
  const themeAlert = panel.getByRole("listitem").filter({ hasText: "合计 26.4%" });
  await expect(themeAlert.getByRole("button", { name: "去复核" })).toHaveCount(0);

  await panel.getByRole("button", { name: "将 AI/电子链 的体检提醒标为已读" }).click();
  await expect(panel.getByText("1 条未读")).toBeVisible();
  await panel.getByRole("button", { name: "将 招商银行 的体检提醒标为已读" }).click();
  await expect(panel.getByText("每日体检新提醒")).toHaveCount(0);
  expect(calls.healthAck).toEqual([
    expect.stringContaining("/portfolio/health/alerts/7/ack"),
    expect.stringContaining("/portfolio/health/alerts/8/ack"),
  ]);
});

test("持仓体检：有持仓缺当期行情时列出原因，不显示总资产", async ({ page }) => {
  await mockPanels(page);
  await page.route("**/api/v1/portfolio/health", (route) =>
    route.fulfill(
      ok({
        ...health,
        totalValue: null,
        findings: [health.findings[2]],
        unavailable: ["招商银行（600036）：实时行情不可用，只有过期缓存"],
        unavailableCodes: ["600036"],
      }),
    ),
  );
  await page.goto("/investment-model");
  const panel = region(page, /持仓体检/);
  await expect(panel.getByText("以下持仓无当期行情，组合权重、现金与回撤未检查：")).toBeVisible();
  await expect(panel.getByText("招商银行（600036）：实时行情不可用，只有过期缓存")).toBeVisible();
  await expect(panel.getByText(/总资产/)).toHaveCount(0);
});

test("净值曲线：显示最新值与区间最大回撤，缺口用虚线跨过", async ({ page }) => {
  await mockPanels(page);
  await page.goto("/investment-model");
  const panel = region(page, /组合净值与回撤/);
  await expect(panel.getByText("99,960 元")).toBeVisible();
  await expect(panel.getByText("2.00%").first()).toBeVisible();
  await expect(panel.getByText("4 天")).toBeVisible();
  await expect(panel.getByText("0.9996")).toBeVisible();
  await expect(panel.getByRole("img", { name: "组合单位净值曲线" })).toBeVisible();
  await expect(panel.getByRole("img", { name: "组合回撤曲线（越低回撤越大）" })).toBeVisible();
  // 每条曲线 3 段，其中 11-03 → 11-10 一段为虚线
  await expect(panel.locator('svg[aria-label="组合单位净值曲线"] line')).toHaveCount(3);
  await expect(panel.locator('svg[aria-label="组合单位净值曲线"] line[stroke-dasharray]')).toHaveCount(1);
});

test("净值曲线：没有快照或只有一天时给出说明而不画曲线", async ({ page }) => {
  await mockPanels(page);
  await page.route("**/api/v1/portfolio/snapshots*", (route) => route.fulfill(ok([])));
  await page.goto("/investment-model");
  const panel = region(page, /组合净值与回撤/);
  await expect(panel.getByText(/还没有快照/)).toBeVisible();

  await page.route("**/api/v1/portfolio/snapshots*", (route) => route.fulfill(ok(snapshots.slice(0, 1))));
  await page.reload();
  await expect(panel.getByText("至少积累两天快照后才会画出曲线。")).toBeVisible();
  await expect(panel.getByRole("img")).toHaveCount(0);
});

test("风控说明文字跟随接口返回的阈值，不写死数值", async ({ page }) => {
  await mockPanels(page);
  const limits = {
    growthTechPositionPct: 2,
    positionPct: 4,
    themePct: 18,
    cashFloorPct: 25,
    drawdownPct: 12,
    overheatedRsi: 75,
  };
  await page.route("**/api/v1/investment-model", (route) =>
    route.fulfill(ok({ ...model, riskLimits: limits })),
  );
  await page.goto("/investment-model?stock=600036");
  await expect(region(page, /持仓体检/)).toContainText(
    "单标的控制线（成长科技 2%、其余 4%）、模型主题合计 18%、现金底线 25%、组合回撤 12%、日 RSI14 > 75，",
  );
  await page.getByText("择时确认与交易后风险预算").click();
  await expect(page.getByText(/执行采用原文范围的保守端/)).toHaveText(
    "执行采用原文范围的保守端：普通单股 4%、成长科技起步 2%、主题合计 18%、现金底线 25%、组合回撤 12%。10%–20% 的试仓比例指单标的目标仓位内部，不是总资产比例。",
  );
});

test("保存持仓后持仓体检自动重新检查", async ({ page }) => {
  const calls = await mockPanels(page);
  await page.goto("/investment-model");
  await expect(region(page, /持仓体检/).getByText("3 项需复核")).toBeVisible();
  const before = calls.health;

  await page.locator("summary", { hasText: "我的持仓" }).click();
  await expect(page.getByRole("textbox", { name: "第 2 条持仓名称", exact: true })).toHaveValue("某短债基金");
  await page.getByRole("spinbutton", { name: "现金", exact: true }).fill("25000");
  await page.getByRole("button", { name: "保存持仓" }).click();
  await expect(page.getByText("已保存。复核时可在风险预算中按持仓推算。")).toBeVisible();
  expect(calls.saved).toBe(1);
  await expect.poll(() => calls.health).toBeGreaterThan(before);
});

test("按持仓推算：完整结果填入四项并注明来源，不完整时不填写", async ({ page }) => {
  await mockPanels(page);
  await page.goto("/investment-model?stock=600036");
  await page.locator("summary", { hasText: "择时确认与交易后风险预算" }).click();
  await page.getByRole("spinbutton", { name: "本次拟买入金额", exact: true }).fill("2000");
  await page.getByRole("button", { name: "按持仓推算" }).click();

  await expect(page.getByRole("spinbutton", { name: "交易后单标的权重（%）", exact: true })).toHaveValue("4.8");
  await expect(page.getByRole("spinbutton", { name: "交易后银行合计权重（%）", exact: true })).toHaveValue("4.8");
  await expect(page.getByRole("spinbutton", { name: "交易后现金及低波动比例（%）", exact: true })).toHaveValue("18");
  await expect(page.getByRole("spinbutton", { name: "当前组合回撤幅度（%）", exact: true })).toHaveValue("4.76");
  await expect(page.getByText(/已按 .* 的持仓推算：总资产 100,000 元，拟买入 2,000 元，2 条持仓。/)).toBeVisible();

  await page.route("**/api/v1/portfolio/risk-budget", (route) =>
    route.fulfill(
      ok({
        ...riskBudget,
        complete: false,
        totalValue: null,
        projectedPositionPct: null,
        projectedThemePct: null,
        cashAfterTradePct: null,
        portfolioDrawdownPct: null,
        problems: ["招商银行（600036）：实时行情不可用，只有过期缓存"],
      }),
    ),
  );
  await page.getByRole("button", { name: "按持仓推算" }).click();
  await expect(page.getByText("未自动填写：招商银行（600036）：实时行情不可用，只有过期缓存")).toBeVisible();
  await expect(page.getByText(/已按 .* 的持仓推算/)).toHaveCount(0);
});

test("资金进出：转出记为负数，记录与删除后体检和净值曲线重新计算", async ({ page }) => {
  const calls = await mockPanels(page);
  await page.goto("/investment-model");
  await expect(region(page, /持仓体检/).getByText("3 项需复核")).toBeVisible();
  await expect(region(page, /组合净值与回撤/).getByText("0.9996")).toBeVisible();

  const flowsPanel = page.locator("details", { has: page.locator("summary", { hasText: "资金进出" }) });
  await flowsPanel.locator("summary").click();
  await expect(page.getByText("还没有记录。没有记录时，回撤按总资产计算。")).toBeVisible();

  // 未填金额不提交
  await flowsPanel.getByRole("button", { name: "记一笔" }).click();
  await expect(flowsPanel.getByText("请填写大于 0 的金额")).toBeVisible();
  expect(calls.cashFlowPosts).toHaveLength(0);

  const healthLoads = calls.health;
  const snapshotLoads = calls.snapshots;
  await flowsPanel.getByRole("combobox", { name: "方向" }).selectOption("out");
  await flowsPanel.getByRole("textbox", { name: "金额（元）" }).fill("30000");
  await flowsPanel.getByRole("textbox", { name: "备注（可选）" }).fill("取出买房首付");
  await flowsPanel.getByRole("button", { name: "记一笔" }).click();
  await expect(flowsPanel.getByText("已记录，回撤已按新记录重新计算")).toBeVisible();
  expect(calls.cashFlowPosts).toEqual([
    { date: expect.stringMatching(/^\d{4}-\d{2}-\d{2}$/), amount: -30000, note: "取出买房首付" },
  ]);
  await expect(flowsPanel.getByText("转出 30,000 元")).toBeVisible();
  await expect(flowsPanel.locator("summary")).toContainText("1 笔");
  await expect.poll(() => calls.health).toBeGreaterThan(healthLoads);
  await expect.poll(() => calls.snapshots).toBeGreaterThan(snapshotLoads);

  const healthBeforeDelete = calls.health;
  await flowsPanel.getByRole("button", { name: /^删除 .* 转出 30,000 元的记录$/ }).click();
  await expect(flowsPanel.getByText("转出 30,000 元")).toHaveCount(0);
  expect(calls.cashFlowDeletes).toEqual([expect.stringContaining("/portfolio/cash-flows/31")]);
  await expect.poll(() => calls.health).toBeGreaterThan(healthBeforeDelete);
});

for (const width of [390, 768, 1440]) {
  test(`${width}px 提醒、体检与净值面板有数据时无横向溢出`, async ({ page }) => {
    await page.setViewportSize({ width, height: 1000 });
    await mockPanels(page);
    await page.goto("/investment-model?stock=600036");
    await expect(region(page, /持仓体检/).getByText("每日体检新提醒")).toBeVisible();
    await expect(region(page, /组合净值与回撤/).getByRole("img", { name: "组合单位净值曲线" })).toBeVisible();
    await expect(region(page, /价格提醒/).getByText("1 条未读")).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true);
    await page.screenshot({ path: `../output/playwright/investment-panels-${width}.png`, fullPage: true });
  });
}
