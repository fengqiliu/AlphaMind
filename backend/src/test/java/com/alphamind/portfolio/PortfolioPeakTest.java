package com.alphamind.portfolio;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PortfolioPeakTest {

    private static PortfolioPeak.Observation obs(String date, double total) {
        return new PortfolioPeak.Observation(LocalDate.parse(date), total);
    }

    private static PortfolioPeak.Flow flow(String date, double amount) {
        return new PortfolioPeak.Flow(LocalDate.parse(date), amount);
    }

    @Test
    void withoutFlowsPeakIsTheLargerOfManualAndSnapshots() {
        var observations = List.of(obs("2026-11-02", 80_000), obs("2026-11-03", 120_000), obs("2026-11-04", 90_000));
        assertEquals(120_000.0, PortfolioPeak.currentPeak(100_000.0, observations, List.of()));
        assertEquals(150_000.0, PortfolioPeak.currentPeak(150_000.0, observations, List.of()));
        assertEquals(120_000.0, PortfolioPeak.currentPeak(null, observations, List.of()));
        assertEquals(100_000.0, PortfolioPeak.currentPeak(100_000.0, List.of(), List.of()));
        assertNull(PortfolioPeak.currentPeak(null, List.of(), List.of()));
    }

    @Test
    void withdrawalScalesThePeakSoItIsNotCountedAsDrawdown() {
        // 100,000 的高点上转出一半：份额减半，以当前规模计的高点变为 50,000。
        var observations = List.of(obs("2026-11-02", 100_000));
        assertEquals(50_000.0, PortfolioPeak.currentPeak(null, observations, List.of(flow("2026-11-03", -50_000))), 1e-6);
    }

    @Test
    void depositDoesNotHideARealLoss() {
        // 100,000 跌到 80,000（回撤 20%）后转入 80,000：高点按比例变为 200,000，当前 160,000 仍是 20% 回撤。
        var observations = List.of(obs("2026-11-02", 100_000), obs("2026-11-03", 80_000));
        double peak = PortfolioPeak.currentPeak(null, observations, List.of(flow("2026-11-04", 80_000)));
        assertEquals(200_000.0, peak, 1e-6);
        assertEquals(0.2, (peak - 160_000) / peak, 1e-9);
    }

    @Test
    void sameDayFlowHappensBeforeThatDaysSnapshot() {
        // 11-03 转出 50,000 且当天快照 50,000：没有涨跌，净值不变。
        var series = PortfolioPeak.navSeries(
                List.of(obs("2026-11-02", 100_000), obs("2026-11-03", 50_000)), List.of(flow("2026-11-03", -50_000)));
        assertEquals(1.0, series.get(1).nav());
        assertEquals(0.0, series.get(1).drawdownPct());
    }

    @Test
    void manualPeakCountsAsEarlierThanAllFlows() {
        // 手填高点 100,000，之后转出 40,000，首个快照 54,000：折算高点 60,000，回撤 10%。
        double peak = PortfolioPeak.currentPeak(100_000.0, List.of(obs("2026-11-03", 54_000)),
                List.of(flow("2026-11-02", -40_000)));
        assertEquals(60_000.0, peak, 1e-6);
    }

    @Test
    void navSeriesTracksUnitValueAcrossFlows() {
        var series = PortfolioPeak.navSeries(List.of(
                obs("2026-11-02", 100_000),
                obs("2026-11-03", 110_000),   // +10%
                obs("2026-11-05", 165_000),   // 转入 55,000 后不涨不跌
                obs("2026-11-06", 148_500)),  // -10%
                List.of(flow("2026-11-04", 55_000)));
        assertEquals(List.of(1.0, 1.1, 1.1, 0.99), series.stream().map(PortfolioPeak.NavPoint::nav).toList());
        assertEquals(List.of(0.0, 0.0, 0.0, 10.0), series.stream().map(PortfolioPeak.NavPoint::drawdownPct).toList());
        assertEquals(148_500.0, series.get(3).totalValue());
    }

    @Test
    void withdrawingEverythingRestartsFromTheNextObservation() {
        var observations = List.of(obs("2026-11-02", 100_000), obs("2026-11-05", 30_000));
        var flows = List.of(flow("2026-11-03", -100_000), flow("2026-11-04", 30_000));
        assertEquals(30_000.0, PortfolioPeak.currentPeak(null, observations, flows));
        var series = PortfolioPeak.navSeries(observations, flows);
        assertEquals(1.0, series.get(1).nav());
        assertEquals(0.0, series.get(1).drawdownPct());
    }

    @Test
    void flowsBeforeAnyObservationWithoutManualPeakAreIgnored() {
        assertEquals(50_000.0, PortfolioPeak.currentPeak(null, List.of(obs("2026-11-03", 50_000)),
                List.of(flow("2026-11-01", 10_000))));
    }
}
