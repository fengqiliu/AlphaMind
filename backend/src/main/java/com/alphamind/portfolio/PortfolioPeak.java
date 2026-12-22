package com.alphamind.portfolio;

import java.time.LocalDate;
import java.util.*;

/**
 * 组合回撤的唯一口径：按单位净值（时间加权）计算，资金转入转出不算涨跌。
 *
 * <p>做法是维护“以当前资金规模计的历史高点”：每次观察到总资产时高点取两者较大者；每笔资金进出把高点按
 * 同样比例缩放（份额变了，每份价值不变）。于是回撤 = (高点 − 总资产) / 高点，与单位净值相对其最高点的跌幅相同。
 *
 * <p>约定：
 * <ul>
 *   <li>某一天的资金进出视为发生在当天收盘快照之前；两次快照之间的进出都算在下一次快照之前。</li>
 *   <li>手填的历史高点视为早于所有资金记录。</li>
 *   <li>某笔转出使组合清零或为负时，此前的高点作废，从下一次观察重新起算。</li>
 * </ul>
 * 没有资金记录时，结果与“手填高点和快照最大值取较大者”完全相同。
 */
public final class PortfolioPeak {

    /** 一笔资金进出：正数转入，负数转出。 */
    public record Flow(LocalDate date, double amount) {}

    /** 一次总资产观察（每日快照）。 */
    public record Observation(LocalDate date, double totalValue) {}

    /** 曲线上的一点：单位净值从首次观察的 1 起算；回撤为百分比，保留两位小数。 */
    public record NavPoint(LocalDate date, double totalValue, double nav, double drawdownPct) {}

    private Double peak;      // 以当前资金规模计的高点
    private Double value;     // 最近一次观察的总资产（含其后已发生的资金进出）
    private Double nav;       // 最近一次观察的单位净值

    private PortfolioPeak(Double manualPeak) {
        if (manualPeak != null && manualPeak > 0) {
            peak = manualPeak;
            value = manualPeak;
        }
    }

    /**
     * 处理完全部快照与资金进出之后、以当前资金规模计的历史高点；没有手填高点也没有快照时为 null。
     * 调用方再与当前总资产取较大者、按 (高点 − 总资产) / 高点 计算回撤。
     */
    public static Double currentPeak(Double manualPeak, List<Observation> observations, List<Flow> flows) {
        var fold = new PortfolioPeak(manualPeak);
        fold.run(observations, flows, null);
        return fold.peak;
    }

    /** 每次快照的单位净值与回撤；不含手填高点（曲线只反映已记录的历史）。 */
    public static List<NavPoint> navSeries(List<Observation> observations, List<Flow> flows) {
        List<NavPoint> points = new ArrayList<>();
        new PortfolioPeak(null).run(observations, flows, points);
        return List.copyOf(points);
    }

    private void run(List<Observation> observations, List<Flow> flows, List<NavPoint> out) {
        List<Observation> obs = observations.stream().sorted(Comparator.comparing(Observation::date)).toList();
        List<Flow> pending = flows.stream().sorted(Comparator.comparing(Flow::date)).toList();
        int f = 0;
        for (Observation o : obs) {
            // 当天及之前的资金进出先于当天的快照。
            while (f < pending.size() && !pending.get(f).date().isAfter(o.date())) apply(pending.get(f++).amount());
            observe(o, out);
        }
        while (f < pending.size()) apply(pending.get(f++).amount());
    }

    private void apply(double amount) {
        if (value == null) return;
        double after = value + amount;
        if (after <= 0) {
            peak = value = nav = null;
            return;
        }
        peak = peak * after / value;
        value = after;
    }

    private void observe(Observation o, List<NavPoint> out) {
        double total = o.totalValue();
        if (total <= 0) return;
        nav = nav == null || value == null ? 1.0 : nav * total / value;
        peak = peak == null ? total : Math.max(peak, total);
        value = total;
        if (out != null) {
            double drawdown = Math.round((peak - total) / peak * 10000.0) / 100.0;
            out.add(new NavPoint(o.date(), total, Math.round(nav * 10000.0) / 10000.0, drawdown));
        }
    }
}
