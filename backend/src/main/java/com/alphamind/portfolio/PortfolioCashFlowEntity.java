package com.alphamind.portfolio;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/** 一笔组合资金进出：amount 正数转入、负数转出，单位元。只增不改。 */
@Entity
@Table(name = "portfolio_cash_flows")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class PortfolioCashFlowEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "flow_date", nullable = false, updatable = false)
    private LocalDate flowDate;
    @Column(name = "amount", nullable = false, updatable = false)
    private double amount;
    @Column(name = "note", length = 200, updatable = false)
    private String note;
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    PortfolioPeak.Flow toFlow() {
        return new PortfolioPeak.Flow(flowDate, amount);
    }
}
