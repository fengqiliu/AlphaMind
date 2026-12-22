package com.alphamind.portfolio;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface PortfolioSnapshotRepository extends JpaRepository<PortfolioSnapshotEntity, LocalDate> {
    List<PortfolioSnapshotEntity> findAllByOrderBySnapshotDateAsc();
}
