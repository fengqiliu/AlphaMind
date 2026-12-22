package com.alphamind.portfolio;

import com.alphamind.time.MarketTime;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 组合净值的每日快照。只记录按当期行情算出的完整总资产；缺行情的日子留空，不补数。
 * 快照记录的是总资产；单位净值与回撤由 {@link PortfolioPeak} 按资金进出记录折算，转入转出不算涨跌。
 */
@Slf4j
@Service
public class PortfolioSnapshotService {

    /** 曲线上的一个点。nav 为单位净值（首个快照为 1）；drawdownPct 是单位净值相对此前最高点的回撤百分比。 */
    public record Point(LocalDate date, double totalValue, double nav, double cashRatioPct, int holdingsCount,
                        double drawdownPct) {}

    public enum Outcome { RECORDED, NO_PORTFOLIO, INCOMPLETE }

    /** 一次记录的结果；INCOMPLETE 时 problems 说明缺哪些行情。 */
    public record Result(Outcome outcome, LocalDate date, Double totalValue, List<String> problems) {}

    private final PortfolioService portfolio;
    private final PortfolioSnapshotRepository repository;
    private final PortfolioCashFlowRepository cashFlows;

    public PortfolioSnapshotService(PortfolioService portfolio, PortfolioSnapshotRepository repository,
                                    PortfolioCashFlowRepository cashFlows) {
        this.portfolio = portfolio;
        this.repository = repository;
        this.cashFlows = cashFlows;
    }

    /** 记录今天的快照；同一天重复调用只覆盖当天一行。 */
    public Result record() {
        LocalDate today = MarketTime.today();
        var profile = portfolio.get();
        if (profile.isEmpty()) return new Result(Outcome.NO_PORTFOLIO, today, null, List.of());
        var valuation = portfolio.valuation(profile.get());
        Double total = valuation.totalValue();
        if (total == null) return new Result(Outcome.INCOMPLETE, today, null, valuation.problems());
        double liquid = profile.get().cash() + profile.get().lowVolatility();
        repository.save(new PortfolioSnapshotEntity(today, total, ratio(liquid, total),
                profile.get().holdings().size(), OffsetDateTime.now(MarketTime.ZONE)));
        return new Result(Outcome.RECORDED, today, total, List.of());
    }

    /** 最近 days 天的快照，按日期升序；净值与回撤按全部历史快照与资金进出计算，不受窗口截断影响。 */
    public List<Point> history(int days) {
        var flows = cashFlows.findAllByOrderByFlowDateAscIdAsc().stream().map(PortfolioCashFlowEntity::toFlow).toList();
        return toPoints(repository.findAllByOrderBySnapshotDateAsc(), flows, MarketTime.today().minusDays(days));
    }

    static List<Point> toPoints(List<PortfolioSnapshotEntity> ascending, List<PortfolioPeak.Flow> flows, LocalDate from) {
        Map<LocalDate, PortfolioSnapshotEntity> byDate = new HashMap<>();
        ascending.forEach(s -> byDate.put(s.getSnapshotDate(), s));
        var series = PortfolioPeak.navSeries(ascending.stream()
                .map(s -> new PortfolioPeak.Observation(s.getSnapshotDate(), s.getTotalValue())).toList(), flows);
        List<Point> points = new ArrayList<>();
        for (var nav : series) {
            if (nav.date().isBefore(from)) continue;
            var snapshot = byDate.get(nav.date());
            points.add(new Point(nav.date(), nav.totalValue(), nav.nav(), snapshot.getCashRatio(),
                    snapshot.getHoldingsCount(), nav.drawdownPct()));
        }
        return List.copyOf(points);
    }

    private static double ratio(double part, double whole) {
        return Math.round(part / whole * 10000.0) / 100.0;
    }
}
