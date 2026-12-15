package com.alphamind.controller;

import com.alphamind.investment.PersonalModelDefinition;
import com.alphamind.investment.RiskLimits;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** GET /investment-model 的响应：模型定义保持原有顶层结构，只新增 riskLimits。 */
class PersonalInvestmentModelResponseTest {

    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    private static PersonalModelDefinition definition() {
        var asset = new PersonalModelDefinition.Asset("600036", "招商银行", "银行", "金融",
                List.of(new PersonalModelDefinition.Band(1, 30, 33)), "PB", "ROE", "资产质量", Map.of(), false);
        return new PersonalModelDefinition("pm", "个人模型", "1.1", "2026-10-16", "模型.docx", "abc", "原则", List.of(asset));
    }

    @Test
    void definitionFieldsStayAtTopLevelAndRiskLimitsIsAdded() throws Exception {
        PersonalModelDefinition def = definition();
        JsonNode before = mapper.valueToTree(def);
        JsonNode after = mapper.valueToTree(new PersonalInvestmentModelController.ModelResponse(def, RiskLimits.VIEW));

        Set<String> expected = new TreeSet<>();
        before.fieldNames().forEachRemaining(expected::add);
        expected.add("riskLimits");
        Set<String> actual = new TreeSet<>();
        after.fieldNames().forEachRemaining(actual::add);
        assertEquals(expected, actual);
        before.fieldNames().forEachRemaining(name -> assertEquals(before.get(name), after.get(name), name));
    }

    @Test
    void riskLimitsComeFromTheConstants() {
        JsonNode limits = mapper.valueToTree(
                new PersonalInvestmentModelController.ModelResponse(definition(), RiskLimits.VIEW)).get("riskLimits");

        assertEquals(RiskLimits.GROWTH_TECH_POSITION_PCT, limits.get("growthTechPositionPct").asDouble());
        assertEquals(RiskLimits.POSITION_PCT, limits.get("positionPct").asDouble());
        assertEquals(RiskLimits.THEME_PCT, limits.get("themePct").asDouble());
        assertEquals(RiskLimits.CASH_FLOOR_PCT, limits.get("cashFloorPct").asDouble());
        assertEquals(RiskLimits.DRAWDOWN_PCT, limits.get("drawdownPct").asDouble());
        assertEquals(RiskLimits.OVERHEATED_RSI, limits.get("overheatedRsi").asDouble());
        assertEquals(6, limits.size());
    }
}
