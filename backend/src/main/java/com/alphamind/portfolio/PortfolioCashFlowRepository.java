package com.alphamind.portfolio;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PortfolioCashFlowRepository extends JpaRepository<PortfolioCashFlowEntity, Long> {
    List<PortfolioCashFlowEntity> findAllByOrderByFlowDateAscIdAsc();
}
