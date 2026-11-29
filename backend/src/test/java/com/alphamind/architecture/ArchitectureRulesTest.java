package com.alphamind.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 把 docs/architecture 中的依赖方向规则固化为测试：只扫描 {@code src/main/java} 源码，
 * 不依赖 Spring 上下文和第三方架构库。依赖同时统计 import 和代码中的全限定名引用。
 *
 * <p>规则被打破时，优先调整代码的依赖方向；确需放宽时，先在 docs/architecture/决策记录.md
 * 写明理由，再修改这里的允许清单。
 */
class ArchitectureRulesTest {

    private static final Path MAIN = Path.of("src/main/java/com/alphamind");
    private static final String ROOT = "(root)";
    private static final Pattern PACKAGE = Pattern.compile("^\\s*package\\s+([\\w.]+);", Pattern.MULTILINE);
    private static final Pattern REFERENCE = Pattern.compile("\\bcom\\.alphamind\\.[\\w.]*\\w");

    /** 单遍识别，避免字符串里的 "/*"、"//" 被误当成注释（例如 "*&#47;*" 这类 MIME 字面量）。 */
    private static final Pattern NON_CODE = Pattern.compile(
            "\"\"\"[\\s\\S]*?\"\"\"|\"(?:\\\\.|[^\"\\\\\\n])*\"|'(?:\\\\.|[^'\\\\\\n])+'|/\\*[\\s\\S]*?\\*/|//[^\\n]*");

    /** 顶层包 → 依赖的顶层包 → 造成依赖的源文件。 */
    private static final Map<String, Map<String, Set<String>>> GRAPH = scan();

    @Test
    void nothingDependsOnControllers() {
        assertOnlyDependents("controller", Set.of());
    }

    @Test
    void onlyUseCasesDependOnAgents() {
        assertOnlyDependents("agent", Set.of("service"));
    }

    @Test
    void agentsDoNotDependOnUseCasesOrControllers() {
        assertNoDependency("agent", "service");
        assertNoDependency("agent", "controller");
    }

    @Test
    void llmInfrastructureDependsOnlyOnSharedModel() {
        assertOnlyDependencies("llm", Set.of("model"));
    }

    /** 两级缓存是纯基础设施，被 market / news / fundamental 共用，自身不依赖任何业务包。 */
    @Test
    void cacheInfrastructureHasNoInternalDependencies() {
        assertOnlyDependencies("cache", Set.of());
    }

    /** investment / portfolio 通过 AnalysisHistoryService 读写报告，是已记录的例外（任务池 A3/A5）。 */
    @Test
    void useCaseLayerHasNoNewDependents() {
        assertOnlyDependents("service", Set.of("controller", "investment", "portfolio"));
    }

    @Test
    void marketTimeZoneIsDefinedOnce() {
        List<String> offenders = new ArrayList<>();
        sources().forEach(file -> {
            if (file.endsWith(Path.of("model", "MarketClock.java"))) return;
            if (read(file).contains("\"Asia/Shanghai\"")) offenders.add(MAIN.relativize(file).toString());
        });
        assertTrue(offenders.isEmpty(),
                "市场时区只能在 model/MarketClock 中定义，请改用 MarketClock.ZONE / MarketClock.ZONE_ID: " + offenders);
    }

    @Test
    void scannerSeesTheWholeCodebase() {
        assertTrue(GRAPH.keySet().containsAll(Set.of("agent", "controller", "service", "llm", "market", "model")),
                "依赖扫描没有找到预期的包，工作目录应为 backend/: " + GRAPH.keySet());
    }

    // ── 断言 ──────────────────────────────────────────────────────────────────

    private static void assertNoDependency(String from, String to) {
        Set<String> files = GRAPH.getOrDefault(from, Map.of()).getOrDefault(to, Set.of());
        assertTrue(files.isEmpty(), from + " 不应依赖 " + to + "，违规文件: " + files);
    }

    private static void assertOnlyDependencies(String from, Set<String> allowed) {
        Map<String, Set<String>> violations = new TreeMap<>();
        GRAPH.getOrDefault(from, Map.of()).forEach((to, files) -> {
            if (!allowed.contains(to)) violations.put(to, files);
        });
        assertTrue(violations.isEmpty(), from + " 只允许依赖 " + allowed + "，额外依赖: " + violations);
    }

    private static void assertOnlyDependents(String to, Set<String> allowed) {
        Map<String, Set<String>> violations = new TreeMap<>();
        GRAPH.forEach((from, targets) -> {
            Set<String> files = targets.get(to);
            if (files != null && !allowed.contains(from)) violations.put(from, files);
        });
        assertTrue(violations.isEmpty(), "只允许 " + allowed + " 依赖 " + to + "，违规: " + violations);
    }

    // ── 扫描 ──────────────────────────────────────────────────────────────────

    private static Map<String, Map<String, Set<String>>> scan() {
        Map<String, Map<String, Set<String>>> graph = new TreeMap<>();
        sources().forEach(file -> {
            String code = stripCommentsAndStrings(read(file));
            Matcher pkg = PACKAGE.matcher(code);
            if (!pkg.find()) return;
            String ownPackage = pkg.group(1);
            String from = topLevel(ownPackage + ".X");
            Matcher ref = REFERENCE.matcher(code);
            while (ref.find()) {
                String to = topLevel(ref.group());
                if (!to.equals(from)) {
                    graph.computeIfAbsent(from, k -> new TreeMap<>())
                            .computeIfAbsent(to, k -> new TreeSet<>())
                            .add(MAIN.relativize(file).toString());
                }
            }
        });
        return graph;
    }

    /** com.alphamind.market.service.X → market；com.alphamind.AlphaMindApplication → (root)。 */
    static String topLevel(String qualifiedName) {
        String[] parts = qualifiedName.split("\\.");
        if (parts.length < 3 || Character.isUpperCase(parts[2].charAt(0))) return ROOT;
        return parts[2];
    }

    static String stripCommentsAndStrings(String source) {
        return NON_CODE.matcher(source).replaceAll(match -> match.group().startsWith("\"") ? "\"\"" : " ");
    }

    private static List<Path> sources() {
        if (!Files.isDirectory(MAIN)) {
            throw new IllegalStateException("找不到 " + MAIN.toAbsolutePath() + "，请在 backend/ 目录运行测试");
        }
        try (Stream<Path> files = Files.walk(MAIN)) {
            return files.filter(path -> path.toString().endsWith(".java")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
