package com.bank.crm.module.churn.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ChurnStatsVO {

    private long totalCount;
    private long warningCount;
    private long reprievingCount;
    private long confirmedCount;
    private long recoveredCount;

    /**
     * 当前处于预警中或暂缓挽留中的风险敞口 AUM 总额
     */
    private BigDecimal atRiskAum = BigDecimal.ZERO;

    private int thresholdDays;
}
