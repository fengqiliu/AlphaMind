package com.alphamind.architecture;

import com.alphamind.investment.PersonalModelDefinition;
import com.alphamind.investment.RiskLimits;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 个人模型的风控阈值只在 {@link RiskLimits} 定义。复核引擎与持仓体检曾各写一份，
 * 改一处忘一处会让“复核通过”和“体检越线”对同一持仓给出相反结论。
 */
class RiskLimitsArchitectureTest {
    private static final String CANONICAL = "com/alphamind/investment/RiskLimits.java";
    /** 模型类别名在 investment / portfolio 中只能经 RiskLimits 判断；StockCatalog 的行业标签是另一种语义。 */
    private static final Pattern CATEGORY_LITERAL = Pattern.compile("\"(成长科技|黄金矿股ETF)\"");

    @Test
    void modelCategoriesAreOnlyComparedThroughRiskLimits() {
        List<String> violations = SourceScan.mainSources()
                .filter(source -> source.path().startsWith(SourceScan.MAIN.resolve("com/alphamind/investment"))
                        || source.path().startsWith(SourceScan.MAIN.resolve("com/alphamind/portfolio")))
                .filter(source -> !source.path().endsWith(CANONICAL))
                .flatMap(source -> source.linesMatching(CATEGORY_LITERAL))
                .toList();
        assertEquals(List.of(), violations, "请改用 RiskLimits.positionLimit / isGoldMinerEtf");
    }

    private static PersonalModelDefinition.Asset asset(String category) {
        return new PersonalModelDefinition.Asset("000000", "测试", category, "主题", List.of(), "", "", "", Map.of(), false);
    }

    @Test
    void positionLimitFollowsTheModelCategory() {
        assertEquals(3, RiskLimits.positionLimit(asset("成长科技")));
        assertEquals(5, RiskLimits.positionLimit(asset("银行")));
        assertEquals(5, RiskLimits.positionLimit(null), "模型外标的按普通个股");
        assertTrue(RiskLimits.isGoldMinerEtf(asset("黄金矿股ETF")));
        assertFalse(RiskLimits.isGoldMinerEtf(null));
    }
}
