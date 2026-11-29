package com.alphamind.investment.alert;

import com.alphamind.config.SingleFlight;
import com.alphamind.model.MarketClock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 交易时段每 15 分钟检查一次档位。默认开启，可用 ALPHAMIND_ALERTS_CRON 修改，设为 "-" 关闭。
 * 与手动触发共用同一把锁，避免同一档位被并发写出两条提醒。
 */
@Slf4j
@Component
public class PriceAlertJob {
    private final PriceAlertService service;
    private final SingleFlight flight = new SingleFlight("价格档位检查");

    public PriceAlertJob(PriceAlertService service) {
        this.service = service;
    }

    @Scheduled(cron = "${alphamind.alerts.cron:0 */15 9-15 * * MON-FRI}", zone = MarketClock.ZONE_ID)
    public void scheduled() {
        runOnce().ifPresent(summary -> {
            if (summary.created() > 0 || !summary.failed().isEmpty() || !summary.skippedStale().isEmpty()) {
                log.info("价格档位检查: 检查 {} 个，新提醒 {} 条，过期缓存跳过 {}，取数失败 {}",
                        summary.checked(), summary.created(), summary.skippedStale(), summary.failed());
            }
        });
    }

    /** 跑一轮；上一轮未结束或出错时返回 empty。 */
    public Optional<PriceAlertService.Summary> runOnce() {
        return flight.run(service::checkAll);
    }
}
