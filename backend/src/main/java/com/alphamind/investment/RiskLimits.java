package com.alphamind.investment;

/**
 * 个人模型组合风控阈值的唯一来源，复核引擎（Gate 5、RSI 过热说明）与持仓体检共用。
 * 取原文范围的保守端：普通单股 5%、成长科技起步 3%、主题合计 20%、现金底线 15%、组合回撤 20%、日 RSI14 &gt; 70 过热。
 * 黄金矿股 ETF 的仓位上限由每次复核人工填写，因此不在这里给数值。
 *
 * <p>阈值属于模型规则，不属于通用分析：通用 Agent 的 RSI12 超买线等不要引用这里。
 */
public final class RiskLimits {
    public static final String GROWTH_TECH = "成长科技";
    public static final String GOLD_MINER_ETF = "黄金矿股ETF";

    public static final double GROWTH_TECH_POSITION_PCT = 3;
    public static final double POSITION_PCT = 5;
    public static final double THEME_PCT = 20;
    public static final double CASH_FLOOR_PCT = 15;
    public static final double DRAWDOWN_PCT = 20;
    public static final double OVERHEATED_RSI = 70;

    /** 前端说明文字读取的阈值（百分比为 0–100 的数）；与上面的常量同源，不单独维护。 */
    public record View(double growthTechPositionPct, double positionPct, double themePct,
                       double cashFloorPct, double drawdownPct, double overheatedRsi) {}

    public static final View VIEW = new View(GROWTH_TECH_POSITION_PCT, POSITION_PCT, THEME_PCT,
            CASH_FLOOR_PCT, DRAWDOWN_PCT, OVERHEATED_RSI);

    private RiskLimits() {}

    /** 单标的控制线；模型外标的（asset 为 null）按普通个股。 */
    public static double positionLimit(PersonalModelDefinition.Asset asset) {
        return asset != null && GROWTH_TECH.equals(asset.category()) ? GROWTH_TECH_POSITION_PCT : POSITION_PCT;
    }

    public static boolean isGoldMinerEtf(PersonalModelDefinition.Asset asset) {
        return asset != null && GOLD_MINER_ETF.equals(asset.category());
    }
}
