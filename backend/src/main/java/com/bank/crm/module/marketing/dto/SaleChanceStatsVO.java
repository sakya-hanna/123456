package com.bank.crm.module.marketing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaleChanceStatsVO {

    private long totalCount;
    private long unassignedCount;
    private long developingCount;
    private long successCount;
    private long failedCount;
    private long highValueCount;
}
