# 架构地图

> 本目录记录 AlphaMind 的架构现状、目标与治理过程。项目约定的单一事实来源仍是根目录 [`AGENTS.md`](../../AGENTS.md)；这里只放架构视角的地图与治理记录。
>
> - [问题清单与任务池](./任务池.md)：已发现的问题、优先级与状态
> - [决策记录](./决策记录.md)：每项结构性改动的 ADR
> - [进度](./进度.md)：每轮治理做了什么、如何验证

基线：`main @ fa8c2f7`（2026-11-30）。后端 237 个 Java 文件 / 约 17k 行，前端 83 个 TS/TSX 文件 / 约 8.4k 行。

## 1. 系统分层

```
浏览器 ── Next.js 16（frontend/）
            │  相对路径 /api/v1/**，next.config.ts 重写到 BACKEND_API_ORIGIN
            ▼
Spring Boot 3.5（backend/）
  controller ── REST（ApiResponse 信封）与 SSE（原始 event 帧）
      │
  用例层 ── service/AnalysisService、ChatService、investment/*AnalysisService …
      │
  编排 ── PipelineOrchestrator（阶段 1–4）→ DebateOrchestrator（阶段 5，仅 DEBATE）
      │
  agent ── BaseAgent + 8 个单例 Agent，ThreadLocal 上下文，llmCall() 失败返回 null 走模板
      │
  领域与数据 ── market / news / fundamental / scoring / strategy / investment / portfolio / ledger / archive
      │
  基础设施 ── PostgreSQL（Flyway V1–V11）、Redis（可选，均有本地兜底）、外部行情/新闻 HTTP
```

## 2. 后端模块地图

| 包 | 文件/行 | 职责 | 备注 |
|---|---|---|---|
| `agent` | 10 / 1.9k | 8 个分析 Agent、`AgentRouter`、`BaseAgent`（上下文与 LLM 调用） | 单例 + ThreadLocal，编排器负责 `clearContext()` |
| `service` | 12 / 2.2k | **混合包**：分析用例、两个编排器、报告持久化与映射、聊天、记忆（Redis/向量）、LLM 管理、Prompt 版本、股票目录与自选股 | 见问题 A3；LLM 与股票目录已迁出（A1） |
| `llm` | 2 / 0.5k | `LlmManager`（多模型调用与熔断）、`PromptManager`（Prompt 版本） | A1 新建；只依赖 `model` |
| `controller` | 8 / 0.7k | REST/SSE 入口 | 部分控制器内联 `try/catch IllegalArgumentException → 400` |
| `market` | 16 / 1.1k | 行情提供方链、两级缓存、`ResilientMarketDataService`、`StockQuoteService` | 读取顺序严格：新鲜缓存 → 实时 → 标注过期缓存 → 异常 |
| `news` | 7 / 0.6k | 新闻提供方、缓存、正文抓取、标题情绪 | 实时抓取旁路写入 `archive` |
| `fundamental` | 8 / 0.5k | 基本面提供方与缓存 | |
| `scoring` | 3 / 0.3k | `TechnicalScoring`（与回测共用）、`AnalysisScoringPolicy` | 已是单一实现 |
| `strategy` | 7 / 0.3k | 策略档案、模式解析、信号规划 | |
| `investment` | 15 / 0.8k | 个人模型（定义、引擎、价格档位）、复核复用、价格提醒 | `PriceZones.classify` 为档位唯一规则 |
| `portfolio` | 19 / 0.9k | 手工持仓、风险预算、体检、体检提醒、净值快照 | |
| `ledger` | 8 / 0.4k | 信号结果账本 | 复用 `backtest` 的成本与回放口径 |
| `archive` | 6 / 0.3k | 新闻/情绪只追加存档 | |
| `backtest` | 14 / 0.6k | 技术分回测（手动运行）与共享口径 `Costs`、`TechnicalReplay` | |
| `config` | 8 / 0.3k | 令牌门禁、CORS、IO 线程池、Redis、调度、Spring AI | |
| `model/*`、`repository` | 32 / 1.2k | DTO、早期实体（报告、聊天、自选股）、枚举、JPA 仓库 | 新模块的实体/仓库放在各自领域包内 |

## 3. 包依赖图（基线）

由 `import` 统计得到。注意：只看 import 会漏掉代码中的全限定名引用（例如 `AnalysisReportDTO` 直接写 `com.alphamind.investment.PersonalModelAssessment`），完整结论见下方"强连通分量"。

```mermaid
graph LR
  controller --> service & investment & portfolio & ledger & news & fundamental & strategy & model
  service --> agent & market & news & repository & model
  agent --> service
  agent --> market & news & scoring & strategy & archive & model
  investment --> portfolio
  portfolio --> investment
  portfolio --> market & service & config
  investment --> market & fundamental & service & model
  news --> archive
  archive --> news
  archive --> service
  ledger --> backtest & market
  backtest --> market & scoring & service
  model --> fundamental & news
  scoring --> model
  strategy --> model
```

**强连通分量（import + 全限定名）**：基线时除 `investment`、`portfolio`、`config`、`repository` 之外，13 个包里有 11 个处在同一个大环中；把全限定名引用也算上后，所有 13 个业务包都在一个环里。根因只有少数几条"回头边"：

1. `model → investment`：通用报告 `AnalysisReportDTO.personalModel` 内嵌整个个人模型评估对象图——这是"个人报告复用通用报告"的产品设计，改动它会触及报告契约（A5，待确认）。
2. `model → news`：`StockNewsDTO` 放在共享 DTO 包，却依赖新闻领域类型（已修复：移入 `news.service`）。
3. `archive/backtest → service`：静态参考数据 `StockCatalog` 困在用例层（已修复：移入 `market.service`）。
4. `agent → service`：LLM 基础设施放在用例层（已修复：独立为 `llm` 包）。

因此治理的可执行目标不是"零环"，而是**分层方向规则**（见 `ArchitectureRulesTest`），在不触碰报告契约的前提下阻止新的倒置依赖。

基线中的环与倒置：

| 边 | 由哪些类造成 | 判断 |
|---|---|---|
| `agent ⇄ service` | `BaseAgent → LlmManager, PromptManager`；`service` 编排器 → agent | LLM 基础设施放错包（A1） |
| `investment ⇄ portfolio` | `PersonalModelReview → RiskBudget`；`PortfolioService → PersonalModelCatalog …` | 复核表单携带组合推算结果作为"依据快照"（A5） |
| `news ⇄ archive` | `StockNewsService → ArchiveService`；`ArchiveService → NewsSnapshot` | 旁路存档的天然双向（A6） |
| `model → fundamental/news` | `FundamentalsDTO`、`StockNewsDTO` 依赖领域类型 | 共享 DTO 包反向依赖领域包（低优先） |
| `archive/backtest/portfolio/investment → service` | `StockCatalog`、`AnalysisHistoryService` | 两个被广泛依赖的类困在混合包里（A3） |

## 4. 状态所有权地图

| 状态 | 存储 | 唯一写入方 | 读取方 | 约束 |
|---|---|---|---|---|
| 分析报告 `analysis_reports` | PG（jsonb） | `AnalysisHistoryService`（经 `AnalysisReportMapper`） | 历史、个人模型复核复用、组合、账本 | 只追加；查询库层限 50 |
| 聊天 `chat_sessions/messages` | PG + Redis（`MemoryService`，本地兜底） | `ChatService` / `MemoryService` | 聊天 | |
| 自选股 `watchlist_items` | PG | `StockService` | 自选股页 | `userId` 默认 `default` |
| `stock_info` | PG（V1 建表） | **无** | **无** | 未被代码使用（A9） |
| 新闻/情绪存档 | PG | `ArchiveService` | 回测 | 只追加，按 `fetched_at/computed_at` 过滤 |
| 信号结果 `signal_outcomes` | PG | `SignalLedgerService` | 表现页、历史详情 | 到期写一次，不更新 |
| 价格提醒 + 档位状态 | PG | `PriceAlertService` | 个人模型页 | 仅更深档位触发 |
| 持仓 `portfolio_profile` | PG（单行） | `PortfolioService` | Gate 5、体检、快照 | 手工维护 |
| 净值快照 | PG | `PortfolioSnapshotService` | 快照面板、回撤峰值 | 同日覆盖 |
| 体检提醒 + 状态 | PG | `PortfolioHealthAlertService` | 体检面板 | 先写提醒再改状态 |
| 行情/基本面/新闻缓存 | Redis + 进程内 Map | 各自 `*CacheService`，均委托 `cache/TieredSnapshotCache` | 各自数据服务 | 基线时同一机制写了 4 份，已收敛（A7） |
| Prompt 版本 | **进程内 Map** | `PromptManager` | `BaseAgent` | 重启丢失管理端改动（记录，不在本轮改） |
| LLM 熔断状态 | 进程内 Map | `LlmManager` | Admin 健康接口 | |
| Agent 请求上下文 | ThreadLocal | 编排器 / Agent | Agent | 编排器 `finally` 中清理 |
| 定时任务运行锁 | 进程内（`config/SingleFlight`） | 各 Job 持有一个实例 | 手动触发端点（409） | 基线时写了 5 份，已收敛（A4） |
| 前端分析会话 | Zustand `stores/analysis.ts` + `useAnalysisSession` | `useSSE` 事件 | 分析页 | 唯一 EventSource 所有者 |

## 5. 行为基线

| 门 | 内容 | 基线结果 |
|---|---|---|
| 后端单测 | `mvn test`：63 个测试类、281 个 `@Test`，纯 JUnit/Mockito，离线 | CI 通过（`6cdba55`） |
| 前端 lint | `eslint`（next core-web-vitals + typescript） | 见进度记录 |
| 前端类型门 | `next build` | 见进度记录 |
| E2E | Playwright 17 个 spec，需要前端 dev server，部分需要后端与 PG | 未纳入 CI（依赖运行中的后端和数据库） |

对外契约（治理期间不得改变）：`AGENTS.md` 的 API Contract 一节、SSE 事件名与顺序、`ApiResponse` 信封（错误同样是 HTTP 200 + body `code`）、Flyway 已应用迁移不可修改、报告 JSON 字段。

## 6. 目标架构与规则

不追求目录形式统一，只消除会让并行修改互相踩踏的结构：

1. **一处定义**：市场时区、单次运行锁、API 信封拆包、Agent 指令各只有一个实现/一份文档。
2. **无包环**：基础设施（LLM、时钟、缓存机制）不依赖用例层；用例层依赖领域，领域不依赖用例层。
3. **领域包自带实体与仓库**（新模块已如此）；早期的 `model/entity`、`repository` 保持原样，不做纯搬迁。
4. **约束可执行**：规则用测试或 lint 固化，而不是只写在文档里（见 `ArchitectureRulesTest`）。
