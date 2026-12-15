package com.bank.crm.module.dashboard.service;

import com.bank.crm.common.BankCrmConstants;
import com.bank.crm.module.churn.entity.CrmCustomerChurn;
import com.bank.crm.module.churn.mapper.CrmCustomerChurnMapper;
import com.bank.crm.module.customer.entity.CrmCustomer;
import com.bank.crm.module.customer.mapper.CrmCustomerMapper;
import com.bank.crm.module.dashboard.dto.DashboardOverviewVO;
import com.bank.crm.module.dashboard.dto.DashboardOverviewVO.ChurnStatItem;
import com.bank.crm.module.dashboard.dto.DashboardOverviewVO.ChurnWarningItem;
import com.bank.crm.module.dashboard.dto.DashboardOverviewVO.FunnelStatItem;
import com.bank.crm.module.dashboard.dto.DashboardOverviewVO.LevelStatItem;
import com.bank.crm.module.dashboard.dto.DashboardOverviewVO.RecentLogItem;
import com.bank.crm.module.dashboard.dto.DashboardOverviewVO.RegionStatItem;
import com.bank.crm.module.marketing.entity.CrmSaleChance;
import com.bank.crm.module.marketing.mapper.CrmSaleChanceMapper;
import com.bank.crm.module.system.entity.SysOperationLog;
import com.bank.crm.module.system.mapper.SysOperationLogMapper;
import com.bank.crm.security.AuthContext;
import com.bank.crm.security.DataScopeHelper;
import com.bank.crm.security.LoginUser;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 经营数据看板多维统计服务（严格遵守 DataScopeHelper 数据范围隔离）
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final Set<String> HIGH_VALUE_LEVELS = Set.of("大客户", "合作伙伴", "战略合作伙伴");

    private final CrmCustomerMapper customerMapper;
    private final CrmSaleChanceMapper saleChanceMapper;
    private final CrmCustomerChurnMapper customerChurnMapper;
    private final SysOperationLogMapper operationLogMapper;

    @Value("${bank-crm.churn.inactive-days:180}")
    private int inactiveDays;

    public DashboardOverviewVO getOverview() {
        LoginUser currentUser = AuthContext.require();
        boolean allScope = DataScopeHelper.isAllScope();
        Long currentUserId = DataScopeHelper.currentUserId();

        // 1. 按数据权限范围查询正式客户
        LambdaQueryWrapper<CrmCustomer> customerQw = new LambdaQueryWrapper<>();
        if (!allScope) {
            customerQw.eq(CrmCustomer::getManagerId, currentUserId);
        }
        List<CrmCustomer> customers = customerMapper.selectList(customerQw);

        // 2. 按数据权限范围查询营销机会
        LambdaQueryWrapper<CrmSaleChance> chanceQw = new LambdaQueryWrapper<>();
        if (!allScope) {
            chanceQw.and(w -> w.eq(CrmSaleChance::getAssigneeId, currentUserId)
                    .or().eq(CrmSaleChance::getCreatorId, currentUserId));
        }
        List<CrmSaleChance> chances = saleChanceMapper.selectList(chanceQw);

        // 3. 按数据权限范围查询流失记录
        LambdaQueryWrapper<CrmCustomerChurn> churnQw = new LambdaQueryWrapper<>();
        if (!allScope) {
            churnQw.eq(CrmCustomerChurn::getManagerId, currentUserId);
        }
        List<CrmCustomerChurn> churns = customerChurnMapper.selectList(churnQw);

        // --- 顶部核心 KPI 聚合 ---
        long totalCustomers = customers.size();
        long activeCustomers = customers.stream()
                .filter(c -> Objects.equals(c.getStatus(), BankCrmConstants.CUSTOMER_NORMAL))
                .count();

        BigDecimal totalAum = customers.stream()
                .map(this::safeAum)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal activeAum = customers.stream()
                .filter(c -> !Objects.equals(c.getStatus(), BankCrmConstants.CUSTOMER_LOST))
                .map(this::safeAum)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        long highValueCustomers = customers.stream()
                .filter(c -> c.getCustomerLevel() != null && HIGH_VALUE_LEVELS.contains(c.getCustomerLevel()))
                .count();
        BigDecimal highValueAum = customers.stream()
                .filter(c -> c.getCustomerLevel() != null && HIGH_VALUE_LEVELS.contains(c.getCustomerLevel()))
                .map(this::safeAum)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal highValueAumRatio = totalAum.compareTo(BigDecimal.ZERO) > 0
                ? highValueAum.multiply(BigDecimal.valueOf(100)).divide(totalAum, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        // 统计尚未进入开放流失池但已超 180 天未下单的正常客户数（辅助主动风控提醒）
        Set<Long> openChurnCustomerIds = churns.stream()
                .filter(ch -> Objects.equals(ch.getStatus(), BankCrmConstants.CHURN_WARNING)
                        || Objects.equals(ch.getStatus(), BankCrmConstants.CHURN_REPRIEVING))
                .map(CrmCustomerChurn::getCustomerId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        LocalDateTime inactiveThreshold = LocalDateTime.now().minusDays(inactiveDays);
        long silentAlertCandidates = customers.stream()
                .filter(c -> Objects.equals(c.getStatus(), BankCrmConstants.CUSTOMER_NORMAL))
                .filter(c -> !openChurnCustomerIds.contains(c.getId()))
                .filter(c -> (c.getLastOrderTime() != null && c.getLastOrderTime().isBefore(inactiveThreshold))
                        || (c.getLastOrderTime() == null && c.getCreatedAt() != null && c.getCreatedAt().isBefore(inactiveThreshold)))
                .count();

        long developingChances = chances.stream()
                .filter(ch -> Objects.equals(ch.getDevStatus(), BankCrmConstants.DEV_DEVELOPING))
                .count();
        long unassignedChances = chances.stream()
                .filter(ch -> Objects.equals(ch.getAssignStatus(), BankCrmConstants.ASSIGN_UNASSIGNED))
                .count();
        long successChances = chances.stream()
                .filter(ch -> Objects.equals(ch.getDevStatus(), BankCrmConstants.DEV_SUCCESS))
                .count();
        long failedChances = chances.stream()
                .filter(ch -> Objects.equals(ch.getDevStatus(), BankCrmConstants.DEV_FAILED))
                .count();
        long archivedChances = successChances + failedChances;
        BigDecimal chanceConversionRate = archivedChances > 0
                ? BigDecimal.valueOf(successChances * 100.0 / archivedChances).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        long warningCount = churns.stream()
                .filter(ch -> Objects.equals(ch.getStatus(), BankCrmConstants.CHURN_WARNING))
                .count();
        long reprievingCount = churns.stream()
                .filter(ch -> Objects.equals(ch.getStatus(), BankCrmConstants.CHURN_REPRIEVING))
                .count();
        long confirmedLossCount = churns.stream()
                .filter(ch -> Objects.equals(ch.getStatus(), BankCrmConstants.CHURN_CONFIRMED))
                .count();
        long recoveredCount = churns.stream()
                .filter(ch -> Objects.equals(ch.getStatus(), BankCrmConstants.CHURN_RECOVERED))
                .count();
        long pendingChurnWarnings = warningCount + reprievingCount;

        // --- 图表 1：五级客群数量与 AUM 构成 ---
        List<LevelStatItem> customerLevelStats = buildLevelStats(customers);

        // --- 图表 2：各地区客户数与 AUM 分布 ---
        List<RegionStatItem> regionStats = buildRegionStats(customers);

        // --- 图表 3：营销机会转化漏斗 ---
        long assignedChances = chances.stream()
                .filter(ch -> Objects.equals(ch.getAssignStatus(), BankCrmConstants.ASSIGN_ASSIGNED))
                .count();
        List<FunnelStatItem> chanceFunnelStats = List.of(
                new FunnelStatItem("总机会", "TOTAL", chances.size()),
                new FunnelStatItem("已指派", "ASSIGNED", assignedChances),
                new FunnelStatItem("开发中", "DEVELOPING", developingChances),
                new FunnelStatItem("开发成功", "DEV_SUCCESS", successChances),
                new FunnelStatItem("开发失败", "DEV_FAILED", failedChances)
        );

        // --- 图表 4：客户流失状态分布 ---
        List<ChurnStatItem> churnStatusStats = List.of(
                new ChurnStatItem(BankCrmConstants.CHURN_WARNING, "预警中", warningCount),
                new ChurnStatItem(BankCrmConstants.CHURN_REPRIEVING, "暂缓流失", reprievingCount),
                new ChurnStatItem(BankCrmConstants.CHURN_CONFIRMED, "确认流失", confirmedLossCount),
                new ChurnStatItem(BankCrmConstants.CHURN_RECOVERED, "已挽回", recoveredCount)
        );

        // --- 底部左栏：高关注流失预警 Top 5（按关联客户 AUM 降序、预警时间降序） ---
        Map<Long, CrmCustomer> customerMap = customers.stream()
                .collect(Collectors.toMap(CrmCustomer::getId, Function.identity(), (a, b) -> a));
        List<ChurnWarningItem> topChurnWarnings = churns.stream()
                .filter(ch -> Objects.equals(ch.getStatus(), BankCrmConstants.CHURN_WARNING)
                        || Objects.equals(ch.getStatus(), BankCrmConstants.CHURN_REPRIEVING))
                .map(ch -> {
                    CrmCustomer cust = customerMap.get(ch.getCustomerId());
                    BigDecimal aum = cust != null ? safeAum(cust) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                    String level = cust != null && StringUtils.hasText(cust.getCustomerLevel())
                            ? cust.getCustomerLevel()
                            : "普通客户";
                    String statusLabel = Objects.equals(ch.getStatus(), BankCrmConstants.CHURN_WARNING) ? "预警中" : "暂缓流失";
                    return ChurnWarningItem.builder()
                            .id(ch.getId())
                            .customerId(ch.getCustomerId())
                            .customerNo(ch.getCustomerNo())
                            .customerName(ch.getCustomerName())
                            .customerLevel(level)
                            .aumBalance(aum)
                            .managerName(ch.getManagerName())
                            .status(ch.getStatus())
                            .statusLabel(statusLabel)
                            .lastOrderTime(ch.getLastOrderTime())
                            .warningTime(ch.getWarningTime())
                            .build();
                })
                .sorted(Comparator.comparing(ChurnWarningItem::getAumBalance, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(ChurnWarningItem::getWarningTime, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(5)
                .toList();

        // --- 底部右栏：最新 8 条关键动态 ---
        List<RecentLogItem> recentLogs = queryRecentLogs(allScope, currentUser);

        return DashboardOverviewVO.builder()
                .scopeMode(allScope ? "ALL" : "SELF")
                .scopeLabel(allScope ? "全行全局经营视图" : "个人管户隔离视图")
                .branchName(currentUser.getBranchName())
                .totalCustomers(totalCustomers)
                .activeCustomers(activeCustomers)
                .totalAum(totalAum)
                .activeAum(activeAum)
                .developingChances(developingChances)
                .unassignedChances(unassignedChances)
                .chanceConversionRate(chanceConversionRate)
                .pendingChurnWarnings(pendingChurnWarnings)
                .confirmedLossCount(confirmedLossCount)
                .highValueCustomers(highValueCustomers)
                .highValueAumRatio(highValueAumRatio)
                .silentAlertCandidates(silentAlertCandidates)
                .customerLevelStats(customerLevelStats)
                .regionStats(regionStats)
                .chanceFunnelStats(chanceFunnelStats)
                .churnStatusStats(churnStatusStats)
                .topChurnWarnings(topChurnWarnings)
                .recentLogs(recentLogs)
                .build();
    }

    private List<LevelStatItem> buildLevelStats(List<CrmCustomer> customers) {
        Map<String, Long> countMap = new LinkedHashMap<>();
        Map<String, BigDecimal> aumMap = new LinkedHashMap<>();
        for (String level : BankCrmConstants.CUSTOMER_LEVELS) {
            countMap.put(level, 0L);
            aumMap.put(level, BigDecimal.ZERO);
        }
        for (CrmCustomer c : customers) {
            String level = StringUtils.hasText(c.getCustomerLevel()) ? c.getCustomerLevel().trim() : "普通客户";
            countMap.put(level, countMap.getOrDefault(level, 0L) + 1L);
            aumMap.put(level, aumMap.getOrDefault(level, BigDecimal.ZERO).add(safeAum(c)));
        }
        List<LevelStatItem> result = new ArrayList<>(countMap.size());
        for (Map.Entry<String, Long> entry : countMap.entrySet()) {
            String lvl = entry.getKey();
            result.add(new LevelStatItem(
                    lvl,
                    entry.getValue(),
                    aumMap.getOrDefault(lvl, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
            ));
        }
        return result;
    }

    private List<RegionStatItem> buildRegionStats(List<CrmCustomer> customers) {
        Map<String, List<CrmCustomer>> grouped = customers.stream()
                .collect(Collectors.groupingBy(
                        c -> StringUtils.hasText(c.getRegion()) ? c.getRegion().trim() : "未分区",
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
        return grouped.entrySet().stream()
                .map(entry -> {
                    BigDecimal aum = entry.getValue().stream()
                            .map(this::safeAum)
                            .reduce(BigDecimal.ZERO, BigDecimal::add)
                            .setScale(2, RoundingMode.HALF_UP);
                    return new RegionStatItem(entry.getKey(), entry.getValue().size(), aum);
                })
                .sorted(Comparator.comparing(RegionStatItem::getAum).reversed()
                        .thenComparing(Comparator.comparingLong(RegionStatItem::getCount).reversed()))
                .toList();
    }

    private List<RecentLogItem> queryRecentLogs(boolean allScope, LoginUser currentUser) {
        LambdaQueryWrapper<SysOperationLog> logQw = new LambdaQueryWrapper<>();
        if (!allScope) {
            String realName = currentUser.getRealName();
            if (StringUtils.hasText(realName)) {
                logQw.and(w -> w.eq(SysOperationLog::getOperatorId, currentUser.getUserId())
                        .or().like(SysOperationLog::getTargetDesc, realName.trim()));
            } else {
                logQw.eq(SysOperationLog::getOperatorId, currentUser.getUserId());
            }
        }
        logQw.orderByDesc(SysOperationLog::getCreatedAt)
                .orderByDesc(SysOperationLog::getId)
                .last("LIMIT 8");
        return operationLogMapper.selectList(logQw).stream()
                .map(log -> RecentLogItem.builder()
                        .id(log.getId())
                        .operatorId(log.getOperatorId())
                        .operatorName(log.getOperatorName())
                        .module(log.getModule())
                        .action(log.getAction())
                        .targetDesc(log.getTargetDesc())
                        .createdAt(log.getCreatedAt())
                        .build())
                .toList();
    }

    private BigDecimal safeAum(CrmCustomer customer) {
        return customer.getAumBalance() == null ? BigDecimal.ZERO : customer.getAumBalance();
    }
}
