package com.alphamind.architecture;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** 架构约束测试用的源码扫描：按行匹配，报告“相对路径:行号: 内容”。不引入额外依赖。 */
final class SourceScan {
    static final Path MAIN = Path.of("src/main/java");

    private SourceScan() {}

    record Source(Path path, List<String> lines) {
        Stream<String> linesMatching(Pattern pattern) {
            return IntStream.range(0, lines.size())
                    .filter(i -> pattern.matcher(lines.get(i)).find())
                    .mapToObj(i -> MAIN.relativize(path) + ":" + (i + 1) + ": " + lines.get(i).strip());
        }

        boolean imports(String packagePrefix) {
            return lines.stream().anyMatch(line -> line.startsWith("import " + packagePrefix));
        }
    }

    static Stream<Source> mainSources() {
        try (Stream<Path> paths = Files.walk(MAIN)) {
            return paths.filter(path -> path.toString().endsWith(".java")).sorted()
                    .map(SourceScan::read).toList().stream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Source read(Path path) {
        try {
            return new Source(path, Files.readAllLines(path));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
