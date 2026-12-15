package com.alphamind.archive;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;

public interface NewsArchiveRepository extends JpaRepository<NewsArchiveEntity, Long> {
    boolean existsByStockCodeAndDedupeKey(String stockCode, String dedupeKey);

    /** 按 {@code zone} 的自然日统计覆盖；{@code since} 之后的天数单独计数。 */
    @Query(value = """
            SELECT count(*) AS rowCount,
                   count(DISTINCT stock_code) AS stockCount,
                   count(DISTINCT CAST(fetched_at AT TIME ZONE :zone AS DATE)) AS dayCount,
                   count(DISTINCT CASE WHEN fetched_at >= :since
                                       THEN CAST(fetched_at AT TIME ZONE :zone AS DATE) END) AS recentDayCount,
                   CAST(EXTRACT(EPOCH FROM min(fetched_at)) * 1000 AS BIGINT) AS firstMillis,
                   CAST(EXTRACT(EPOCH FROM max(fetched_at)) * 1000 AS BIGINT) AS lastMillis
            FROM news_archive
            """, nativeQuery = true)
    ArchiveCoverageRow coverage(@Param("zone") String zone, @Param("since") OffsetDateTime since);
}
