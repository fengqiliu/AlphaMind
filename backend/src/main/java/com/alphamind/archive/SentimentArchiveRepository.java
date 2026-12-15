package com.alphamind.archive;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;

public interface SentimentArchiveRepository extends JpaRepository<SentimentArchiveEntity, Long> {

    /** 与 {@link NewsArchiveRepository#coverage} 同一口径，按 {@code computed_at} 统计。 */
    @Query(value = """
            SELECT count(*) AS rowCount,
                   count(DISTINCT stock_code) AS stockCount,
                   count(DISTINCT CAST(computed_at AT TIME ZONE :zone AS DATE)) AS dayCount,
                   count(DISTINCT CASE WHEN computed_at >= :since
                                       THEN CAST(computed_at AT TIME ZONE :zone AS DATE) END) AS recentDayCount,
                   CAST(EXTRACT(EPOCH FROM min(computed_at)) * 1000 AS BIGINT) AS firstMillis,
                   CAST(EXTRACT(EPOCH FROM max(computed_at)) * 1000 AS BIGINT) AS lastMillis
            FROM sentiment_archive
            """, nativeQuery = true)
    ArchiveCoverageRow coverage(@Param("zone") String zone, @Param("since") OffsetDateTime since);
}
