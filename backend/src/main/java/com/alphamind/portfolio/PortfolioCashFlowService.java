package com.alphamind.portfolio;

import com.alphamind.time.MarketTime;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** 组合资金进出的记录（手动维护）。只增、可删，不修改。 */
@Service
public class PortfolioCashFlowService {

    /** 单笔金额上限（元），只用来挡住明显的误输入。 */
    static final double MAX_AMOUNT = 1e12;

    private final PortfolioCashFlowRepository repository;
    private final Clock clock;

    public PortfolioCashFlowService(PortfolioCashFlowRepository repository) {
        this(repository, Clock.system(MarketTime.ZONE));
    }

    PortfolioCashFlowService(PortfolioCashFlowRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** 按日期升序（同一天按录入先后）。 */
    public List<PortfolioCashFlowEntity> list() {
        return repository.findAllByOrderByFlowDateAscIdAsc();
    }

    /** 记录一笔；日期不能晚于今天（上海），金额不能为 0。 */
    public PortfolioCashFlowEntity add(LocalDate date, double amount, String note) {
        if (date.isAfter(MarketTime.today(clock))) throw new IllegalArgumentException("日期不能晚于今天");
        if (amount == 0 || !Double.isFinite(amount) || Math.abs(amount) > MAX_AMOUNT) {
            throw new IllegalArgumentException("金额需为非 0 的有效数字：转入填正数，转出填负数");
        }
        String trimmed = note == null || note.isBlank() ? null : note.strip();
        return repository.save(new PortfolioCashFlowEntity(null, date, amount, trimmed, OffsetDateTime.now(clock)));
    }

    /** 删除一笔；不存在时返回 false。 */
    public boolean delete(long id) {
        if (!repository.existsById(id)) return false;
        repository.deleteById(id);
        return true;
    }
}
