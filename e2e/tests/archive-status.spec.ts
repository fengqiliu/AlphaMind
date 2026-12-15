import { test, expect, type Page } from "@playwright/test";

/** “信号表现”页的数据积累卡片。接口均为 mock，数值为测试用虚构值。 */

const ok = (data: unknown) => ({ json: { code: 200, data } });

const empty = {
  rows: 0, stocks: 0, days: 0, recentDays: 0, first: null, last: null, missedWeekdays: null, stale: false,
};

const status = {
  news: {
    rows: 1200,
    stocks: 70,
    days: 41,
    recentDays: 20,
    first: "2026-10-01T15:30:00+08:00",
    last: "2026-12-09T15:31:00+08:00",
    missedWeekdays: 0,
    stale: false,
  },
  sentiment: {
    rows: 35,
    stocks: 6,
    days: 12,
    recentDays: 4,
    first: "2026-11-04T10:02:00+08:00",
    last: "2026-12-08T21:15:00+08:00",
    missedWeekdays: 1,
    stale: false,
  },
  scheduled: false,
  cron: null,
  poolSize: 72,
  recentWindowDays: 30,
};

async function mockPage(page: Page, archive: unknown) {
  await page.route("**/api/v1/signals/performance", (route) =>
    route.fulfill(ok({ evaluatedCount: 0, blockedCount: 0, rows: [] })),
  );
  await page.route("**/api/v1/archive/status", (route) => route.fulfill(ok(archive)));
}

const card = (page: Page) => page.getByRole("region", { name: "数据积累" });

test("未启用定时存档时给出提示，并按上海时间列出两份存档的覆盖", async ({ page }) => {
  await mockPage(page, status);
  await page.goto("/performance");
  const c = card(page);
  await expect(c.getByText(/定时存档未启用/)).toBeVisible();
  await expect(c.getByText("ALPHAMIND_ARCHIVE_CRON")).toBeVisible();
  await expect(c.getByText("41 天（近 30 天里 20 天）")).toBeVisible();
  await expect(c.getByText("70 / 72 只")).toBeVisible();
  await expect(c.getByText("1200 条")).toBeVisible();
  // 时间直接取 +08:00 的上海时间，不随浏览器时区变化。
  await expect(c.getByText("2026-10-01 15:30 至 2026-12-09 15:31")).toBeVisible();
  // 舆情只统计实际分析过的标的，不与股票池比较。
  await expect(c.getByText("6 只", { exact: true })).toBeVisible();
  await expect(c.getByText(/可能已中断/)).toHaveCount(0);
});

test("已启用定时存档：显示 cron；新闻长时间无记录提示中断，舆情为空时说明没有存档", async ({ page }) => {
  await mockPage(page, {
    ...status,
    scheduled: true,
    cron: "0 30 15 * * MON-FRI",
    news: { ...status.news, missedWeekdays: 4, stale: true },
    sentiment: empty,
  });
  await page.goto("/performance");
  const c = card(page);
  await expect(c.getByText("0 30 15 * * MON-FRI")).toBeVisible();
  await expect(c.getByText(/定时存档未启用/)).toHaveCount(0);
  await expect(c.getByText(/新闻存档在最后一次之后已有 4 个工作日没有新记录/)).toBeVisible();
  await expect(c.getByText(/舆情存档在最后一次之后/)).toHaveCount(0);
  await expect(c.getByText("还没有存档")).toBeVisible();
});

test("存档状态加载失败不影响信号表现，重试后显示", async ({ page }) => {
  // 开发模式下 effect 会执行两次，所以按“点重试之前一直失败”控制，而不是只失败一次。
  let failing = true;
  await page.route("**/api/v1/signals/performance", (route) =>
    route.fulfill(ok({ evaluatedCount: 0, blockedCount: 0, rows: [] })),
  );
  await page.route("**/api/v1/archive/status", (route) =>
    failing ? route.fulfill({ status: 500, body: "" }) : route.fulfill(ok(status)),
  );
  await page.goto("/performance");
  await expect(page.getByText(/还没有到期的信号/)).toBeVisible();
  const c = card(page);
  await expect(c.getByRole("alert")).toHaveText(/存档状态加载失败/);
  failing = false;
  await c.getByRole("button", { name: "重试" }).click();
  await expect(c.getByText("70 / 72 只")).toBeVisible();
});

for (const width of [390, 1440]) {
  test(`${width}px 数据积累卡片无横向溢出`, async ({ page }) => {
    await page.setViewportSize({ width, height: 1000 });
    await mockPage(page, status);
    await page.goto("/performance");
    await expect(card(page).getByText("70 / 72 只")).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true);
    await page.screenshot({ path: `../output/playwright/archive-status-${width}.png`, fullPage: true });
  });
}
