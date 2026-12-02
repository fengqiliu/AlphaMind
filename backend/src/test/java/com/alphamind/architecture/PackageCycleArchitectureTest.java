package com.alphamind.architecture;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 包循环棘轮：顶层包（com.alphamind.X）之间的依赖环只能减少，不能新增或扩大。
 *
 * <p>{@link #KNOWN_CYCLES} 是 2026-12-02 治理后的存量债务（见 docs/架构治理/进度与任务池.md）。
 * 消除一个环时同步删掉对应条目；新增包依赖若形成新环，本测试失败。
 */
class PackageCycleArchitectureTest {
    private static final Set<Set<String>> KNOWN_CYCLES = Set.of(
            Set.of("config", "model", "news"),
            Set.of("agent", "archive", "service"),
            Set.of("investment", "portfolio"));

    private static final Pattern IMPORT = Pattern.compile("^import (?:static )?com\\.alphamind\\.([a-z]+)\\.");

    @Test
    void packageCyclesOnlyShrink() {
        assertEquals(KNOWN_CYCLES, cycles(dependencyGraph()),
                "包依赖环与已登记的存量不一致：新增的环请解耦；已消除的环请从 KNOWN_CYCLES 删除");
    }

    static Map<String, Set<String>> dependencyGraph() {
        Map<String, Set<String>> graph = new TreeMap<>();
        SourceScan.mainSources().forEach(source -> {
            Path relative = SourceScan.MAIN.resolve("com/alphamind").relativize(source.path());
            if (relative.getNameCount() < 2) return;
            String from = relative.getName(0).toString();
            Set<String> edges = graph.computeIfAbsent(from, key -> new TreeSet<>());
            for (String line : source.lines()) {
                Matcher matcher = IMPORT.matcher(line);
                if (matcher.find() && !matcher.group(1).equals(from)) edges.add(matcher.group(1));
            }
        });
        return graph;
    }

    /** Tarjan 强连通分量；只返回含两个及以上包的分量。 */
    static Set<Set<String>> cycles(Map<String, Set<String>> graph) {
        var state = new Object() {
            int counter;
            final Map<String, Integer> index = new HashMap<>(), low = new HashMap<>();
            final Deque<String> stack = new ArrayDeque<>();
            final Set<String> onStack = new HashSet<>();
            final Set<Set<String>> result = new HashSet<>();

            void visit(String v) {
                index.put(v, counter);
                low.put(v, counter++);
                stack.push(v);
                onStack.add(v);
                for (String w : graph.getOrDefault(v, Set.of())) {
                    if (!index.containsKey(w)) {
                        visit(w);
                        low.put(v, Math.min(low.get(v), low.get(w)));
                    } else if (onStack.contains(w)) {
                        low.put(v, Math.min(low.get(v), index.get(w)));
                    }
                }
                if (low.get(v).equals(index.get(v))) {
                    Set<String> component = new TreeSet<>();
                    String w;
                    do {
                        w = stack.pop();
                        onStack.remove(w);
                        component.add(w);
                    } while (!w.equals(v));
                    if (component.size() > 1) result.add(Set.copyOf(component));
                }
            }
        };
        graph.keySet().forEach(v -> {
            if (!state.index.containsKey(v)) state.visit(v);
        });
        return state.result;
    }

    @Test
    void detectorFindsASimpleCycle() {
        Map<String, Set<String>> graph = Map.of("a", Set.of("b"), "b", Set.of("c"), "c", Set.of("a"), "d", Set.of("a"));
        assertEquals(Set.of(Set.of("a", "b", "c")), cycles(graph));
    }
}
