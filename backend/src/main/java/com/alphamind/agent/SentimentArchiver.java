package com.alphamind.agent;

import com.alphamind.model.dto.MarketDataDTO;
import com.alphamind.model.dto.SentimentDataDTO;

/**
 * 每次舆情计算后的旁路存档出口。由 {@code archive.ArchiveService} 实现，
 * 使 agent 包不依赖 archive 包（archive 经 {@code StockCatalog} 依赖 service，service 又依赖 agent）。
 */
public interface SentimentArchiver {
    /** 存档一次舆情计算的输入与结果。 */
    void archiveSentiment(String stockCode, MarketDataDTO market, SentimentDataDTO sentiment);
}
