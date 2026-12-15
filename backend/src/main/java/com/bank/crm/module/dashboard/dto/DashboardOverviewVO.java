package com.bank.crm.module.dashboard.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 首页经营数据看板聚合视图对象
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardOverviewVO {

    // 数据权限视角元数据
    private String scopeMode;
    private String scopeLabel;
    private String branchName;

    // 顶部核心 KPI
    private long totalCustomers;
    private long activeCustomers;
    private BigDecimal totalAum;
    private BigDecimal activeAum;
    private long developingChances;
    private long unassignedChances;
    private BigDecimal chanceConversionRate;
    private long pendingChurnWarnings;
    private long confirmedLossCount;

    // 银行特色扩展洞察指标（高价值客群占比 & 超180天沉默待扫描预警提示）
    private long highValueCustomers;
    private BigDecimal highValueAumRatio;
    private long silentAlertCandidates;

    // ECharts 图表聚合统计
    private List<LevelStatItem> customerLevelStats;
    private List<RegionStatItem> regionStats;
    private List<FunnelStatItem> chanceFunnelStats;
    private List<ChurnStatItem> churnStatusStats;

    // 底部双栏面板：高关注流失预警 Top 5 & 最新 8 条关键操作动态
    private List<ChurnWarningItem> topChurnWarnings;
    private List<RecentLogItem> recentLogs;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LevelStatItem {
        private String level;
        private long count;
        private BigDecimal aum;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RegionStatItem {
        private String region;
        private long count;
        private BigDecimal aum;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FunnelStatItem {
        private String stage;
        private String code;
        private long count;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChurnStatItem {
        private Integer status;
        private String label;
        private long count;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChurnWarningItem {
        private Long id;
        private Long customerId;
        private String customerNo;
        private String customerName;
        private String customerLevel;
        private BigDecimal aumBalance;
        private String managerName;
        private Integer status;
        private String statusLabel;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime lastOrderTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime warningTime;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentLogItem {
        private Long id;
        private Long operatorId;
        private String operatorName;
        private String module;
        private String action;
        private String targetDesc;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createdAt;
    }
}
