import { defineConfig, globalIgnores } from "eslint/config";
import nextVitals from "eslint-config-next/core-web-vitals";
import nextTs from "eslint-config-next/typescript";

// 架构约束（见 docs/architecture/决策记录.md ADR-005）：
// - 只有 src/api/** 能直接使用 axios 实例，其余代码调用 api 模块的函数，信封由 unwrap* 统一拆包；
// - ECharts 只能经由 src/utils/echarts.ts 按需引入（AGENTS.md）。
const apiLayer = [
  {
    name: "@/api/client",
    importNames: ["default"],
    message: "请调用 src/api/ 中的函数；新请求加到对应的 api 模块，并用 unwrap/unwrapOr/unwrapOptional 拆信封。",
  },
  {
    name: "axios",
    importNames: ["default"],
    message: "请求只在 src/api/ 中发起；其他地方需要时只引入 isAxiosError。",
  },
];
const echartsEntry = [
  {
    // 以 / 开头锚定到包名，避免误伤 @/utils/echarts
    group: ["/echarts", "/echarts/*"],
    message: "请从 @/utils/echarts 引入，并在那里注册新的图表类型。",
  },
];
const restrict = (paths, patterns) => ({
  "no-restricted-imports": ["error", { paths, patterns }],
});

const eslintConfig = defineConfig([
  ...nextVitals,
  ...nextTs,
  { files: ["src/**/*.{ts,tsx}"], rules: restrict(apiLayer, echartsEntry) },
  { files: ["src/api/**/*.ts"], rules: restrict([], echartsEntry) },
  { files: ["src/utils/echarts.ts"], rules: restrict(apiLayer, []) },
  // Override default ignores of eslint-config-next.
  globalIgnores([
    // Default ignores of eslint-config-next:
    ".next/**",
    "out/**",
    "build/**",
    "next-env.d.ts",
  ]),
]);

export default eslintConfig;
