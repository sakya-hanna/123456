package com.bank.crm.module.churn.service;

import com.bank.crm.common.BankCrmConstants;
import com.bank.crm.common.BusinessException;
import com.bank.crm.common.PageResult;
import com.bank.crm.common.PhoneMaskUtil;
import com.bank.crm.module.churn.dto.*;
import com.bank.crm.module.churn.entity.CrmChurnReprieve;
import com.bank.crm.module.churn.entity.CrmCustomerChurn;
import com.bank.crm.module.churn.mapper.CrmChurnReprieveMapper;
import com.bank.crm.module.churn.mapper.CrmCustomerChurnMapper;
import com.bank.crm.module.customer.entity.CrmCustomer;
import com.bank.crm.module.customer.mapper.CrmCustomerMapper;
import com.bank.crm.module.system.service.OperationLogService;
import com.bank.crm.security.AuthContext;
import com.bank.crm.security.DataScopeHelper;
import com.bank.crm.security.LoginUser;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChurnService {

    @Value("${bank-crm.churn.inactive-days:180}")
    private int inactiveDays;

    private final CrmCustomerChurnMapper churnMapper;
    private final CrmChurnReprieveMapper reprieveMapper;
    private final CrmCustomerMapper customerMapper;
    private final OperationLogService operationLogService;

    public PageResult<ChurnVO> pageChurns(ChurnQueryRequest req) {
        int pageNum = Math.max(req.getPageNum(), 1);
        int pageSize = Math.min(Math.max(req.getPageSize(), 1), 100);

        LambdaQueryWrapper<CrmCustomerChurn> qw = new LambdaQueryWrapper<>();
        if (!DataScopeHelper.isAllScope()) {
            qw.eq(CrmCustomerChurn::getManagerId, DataScopeHelper.currentUserId());
        } else {
            if (req.getManagerId() != null) {
                qw.eq(CrmCustomerChurn::getManagerId, req.getManagerId());
            }
            if (StringUtils.hasText(req.getManagerName())) {
                qw.like(CrmCustomerChurn::getManagerName, req.getManagerName().trim());
            }
        }

        if (StringUtils.hasText(req.getCustomerName())) {
            String kw = req.getCustomerName().trim();
            qw.and(w -> w.like(CrmCustomerChurn::getCustomerName, kw)
                    .or()
                    .like(CrmCustomerChurn::getCustomerNo, kw));
        }
        if (req.getStatus() != null) {
            qw.eq(CrmCustomerChurn::getStatus, req.getStatus());
        }

        qw.orderByDesc(CrmCustomerChurn::getWarningTime)
                .orderByDesc(CrmCustomerChurn::getId);

        Page<CrmCustomerChurn> page = churnMapper.selectPage(new Page<>(pageNum, pageSize), qw);
        List<CrmCustomerChurn> entities = page.getRecords();
        if (entities.isEmpty()) {
            return PageResult.of(Collections.emptyList(), page.getTotal(), page.getCurrent(), page.getSize());
        }

        // 批量加载关联客户档案快照与暂缓措施计数，避免 N+1 查询
        Set<Long> customerIds = entities.stream()
                .map(CrmCustomerChurn::getCustomerId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, CrmCustomer> customerMap = customerIds.isEmpty()
                ? Collections.emptyMap()
                : customerMapper.selectByIds(customerIds).stream()
                .collect(Collectors.toMap(CrmCustomer::getId, Function.identity(), (a, b) -> a));

        Set<Long> churnIds = entities.stream()
                .map(CrmCustomerChurn::getId)
                .collect(Collectors.toSet());
        Map<Long, Long> reprieveCountMap = reprieveMapper.selectList(new LambdaQueryWrapper<CrmChurnReprieve>()
                        .in(CrmChurnReprieve::getChurnId, churnIds)
                        .select(CrmChurnReprieve::getChurnId))
                .stream()
                .collect(Collectors.groupingBy(CrmChurnReprieve::getChurnId, Collectors.counting()));

        LocalDateTime now = LocalDateTime.now();
        List<ChurnVO> vos = entities.stream()
                .map(e -> toChurnVO(e, customerMap.get(e.getCustomerId()),
                        reprieveCountMap.getOrDefault(e.getId(), 0L).intValue(), now))
                .toList();

        return PageResult.of(vos, page.getTotal(), page.getCurrent(), page.getSize());
    }

    public ChurnStatsVO getStats() {
        LambdaQueryWrapper<CrmCustomerChurn> qw = new LambdaQueryWrapper<>();
        if (!DataScopeHelper.isAllScope()) {
            qw.eq(CrmCustomerChurn::getManagerId, DataScopeHelper.currentUserId());
        }
        List<CrmCustomerChurn> all = churnMapper.selectList(qw);

        ChurnStatsVO stats = new ChurnStatsVO();
        stats.setTotalCount(all.size());
        stats.setThresholdDays(inactiveDays);

        Set<Long> atRiskCustomerIds = new HashSet<>();
        long warning = 0;
        long reprieving = 0;
        long confirmed = 0;
        long recovered = 0;

        for (CrmCustomerChurn item : all) {
            if (Objects.equals(item.getStatus(), BankCrmConstants.CHURN_WARNING)) {
                warning++;
                if (item.getCustomerId() != null) {
                    atRiskCustomerIds.add(item.getCustomerId());
                }
            } else if (Objects.equals(item.getStatus(), BankCrmConstants.CHURN_REPRIEVING)) {
                reprieving++;
                if (item.getCustomerId() != null) {
                    atRiskCustomerIds.add(item.getCustomerId());
                }
            } else if (Objects.equals(item.getStatus(), BankCrmConstants.CHURN_CONFIRMED)) {
                confirmed++;
            } else if (Objects.equals(item.getStatus(), BankCrmConstants.CHURN_RECOVERED)) {
                recovered++;
            }
        }

        stats.setWarningCount(warning);
        stats.setReprievingCount(reprieving);
        stats.setConfirmedCount(confirmed);
        stats.setRecoveredCount(recovered);

        if (!atRiskCustomerIds.isEmpty()) {
            BigDecimal atRiskAum = customerMapper.selectByIds(atRiskCustomerIds).stream()
                    .map(CrmCustomer::getAumBalance)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            stats.setAtRiskAum(atRiskAum);
        } else {
            stats.setAtRiskAum(BigDecimal.ZERO);
        }
        return stats;
    }

    @Transactional(rollbackFor = Exception.class)
    public ChurnScanResultVO manualScan() {
        if (!DataScopeHelper.isAllScope()) {
            throw BusinessException.forbidden("仅系统管理员或销售经理可执行全行客户流失预警检测");
        }
        return executeScan("手动检测");
    }

    @Transactional(rollbackFor = Exception.class)
    public ChurnScanResultVO executeSystemScan() {
        return executeScan("定时任务");
    }

    private ChurnScanResultVO executeScan(String triggerSource) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cutoff = now.minusDays(inactiveDays);

        // 使用纯 Java 计算的 cutoff 时间参数，确保 MySQL 8.0 与 H2 100% 语法兼容
        LambdaQueryWrapper<CrmCustomer> candidateQw = new LambdaQueryWrapper<>();
        candidateQw.eq(CrmCustomer::getStatus, BankCrmConstants.CUSTOMER_NORMAL)
                .and(w -> w.lt(CrmCustomer::getLastOrderTime, cutoff)
                        .or(o -> o.isNull(CrmCustomer::getLastOrderTime)
                                .lt(CrmCustomer::getCreatedAt, cutoff)))
                .orderByAsc(CrmCustomer::getId);

        List<CrmCustomer> candidates = customerMapper.selectList(candidateQw);
        List<String> newCustomerNames = new ArrayList<>();

        for (CrmCustomer customer : candidates) {
            Long openChurnCount = churnMapper.selectCount(new LambdaQueryWrapper<CrmCustomerChurn>()
                    .eq(CrmCustomerChurn::getCustomerId, customer.getId())
                    .in(CrmCustomerChurn::getStatus,
                            List.of(BankCrmConstants.CHURN_WARNING, BankCrmConstants.CHURN_REPRIEVING)));
            if (openChurnCount != null && openChurnCount > 0) {
                continue;
            }

            CrmCustomerChurn churn = new CrmCustomerChurn();
            churn.setCustomerId(customer.getId());
            churn.setCustomerNo(customer.getCustomerNo());
            churn.setCustomerName(customer.getCustomerName());
            churn.setManagerId(customer.getManagerId());
            churn.setManagerName(customer.getManagerName());
            churn.setLastOrderTime(customer.getLastOrderTime());
            churn.setWarningTime(now);
            churn.setStatus(BankCrmConstants.CHURN_WARNING);
            churn.setCreatedAt(now);
            churn.setUpdatedAt(now);
            churnMapper.insert(churn);

            customer.setStatus(BankCrmConstants.CUSTOMER_WARNING);
            customer.setUpdatedAt(now);
            customerMapper.updateById(customer);

            newCustomerNames.add(customer.getCustomerName());
        }

        String logDesc = newCustomerNames.isEmpty()
                ? String.format("[%s] 执行流失预警扫描（超 %d 天未交易），本次无新增预警客户", triggerSource, inactiveDays)
                : String.format("[%s] 扫描新增 %d 户流失预警客户（阈值 %d 天）：%s",
                triggerSource, newCustomerNames.size(), inactiveDays, String.join("、", newCustomerNames));
        operationLogService.record("客户流失", "流失预警扫描", truncate(logDesc, 250));

        return ChurnScanResultVO.builder()
                .scannedCount(newCustomerNames.size())
                .newCustomerNames(newCustomerNames)
                .thresholdDays(inactiveDays)
                .scanTime(now)
                .build();
    }

    public List<ChurnReprieveVO> listReprieves(Long churnId) {
        CrmCustomerChurn churn = requireChurnWithScope(churnId);
        List<CrmChurnReprieve> list = reprieveMapper.selectList(new LambdaQueryWrapper<CrmChurnReprieve>()
                .eq(CrmChurnReprieve::getChurnId, churn.getId())
                .orderByDesc(CrmChurnReprieve::getCreatedAt)
                .orderByDesc(CrmChurnReprieve::getId));
        return list.stream().map(this::toReprieveVO).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public ChurnReprieveVO addReprieve(Long churnId, ChurnReprieveCreateRequest req) {
        CrmCustomerChurn churn = requireChurnWithScope(churnId);
        assertChurnOpen(churn, "新增暂缓挽留措施");

        LoginUser current = AuthContext.require();
        LocalDateTime now = LocalDateTime.now();

        CrmChurnReprieve reprieve = new CrmChurnReprieve();
        reprieve.setChurnId(churn.getId());
        reprieve.setMeasureContent(req.getMeasureContent().trim());
        reprieve.setResultFeedback(StringUtils.hasText(req.getResultFeedback())
                ? req.getResultFeedback().trim()
                : null);
        reprieve.setOperatorId(current.getUserId());
        reprieve.setOperatorName(current.getRealName());
        reprieve.setCreatedAt(now);
        reprieveMapper.insert(reprieve);

        if (Objects.equals(churn.getStatus(), BankCrmConstants.CHURN_WARNING)) {
            churn.setStatus(BankCrmConstants.CHURN_REPRIEVING);
        }
        churn.setUpdatedAt(now);
        churnMapper.updateById(churn);

        operationLogService.record(
                "客户流失",
                "暂缓流失",
                truncate(String.format("对客户「%s」(%s) 执行暂缓挽留措施：%s",
                        churn.getCustomerName(), churn.getCustomerNo(), reprieve.getMeasureContent()), 250)
        );
        return toReprieveVO(reprieve);
    }

    @Transactional(rollbackFor = Exception.class)
    public void recoverChurn(Long churnId, ChurnRecoverRequest req) {
        CrmCustomerChurn churn = requireChurnWithScope(churnId);
        assertChurnOpen(churn, "标记挽留成功");

        LocalDateTime now = LocalDateTime.now();
        churn.setStatus(BankCrmConstants.CHURN_RECOVERED);
        churn.setUpdatedAt(now);
        churnMapper.updateById(churn);

        CrmCustomer customer = customerMapper.selectById(churn.getCustomerId());
        if (customer != null) {
            customer.setStatus(BankCrmConstants.CUSTOMER_NORMAL);
            customer.setUpdatedAt(now);
            customerMapper.updateById(customer);
        }

        String remarkSuffix = (req != null && StringUtils.hasText(req.getRemark()))
                ? "，说明：" + req.getRemark().trim()
                : "";
        operationLogService.record(
                "客户流失",
                "挽留成功",
                truncate(String.format("客户「%s」(%s) 挽留成功，解除流失预警并恢复正常状态%s",
                        churn.getCustomerName(), churn.getCustomerNo(), remarkSuffix), 250)
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirmLoss(Long churnId, ChurnConfirmLossRequest req) {
        CrmCustomerChurn churn = requireChurnWithScope(churnId);
        assertChurnOpen(churn, "确认客户流失");

        LocalDateTime now = LocalDateTime.now();
        churn.setStatus(BankCrmConstants.CHURN_CONFIRMED);
        churn.setLossReason(req.getLossReason().trim());
        churn.setConfirmLossTime(now);
        churn.setUpdatedAt(now);
        churnMapper.updateById(churn);

        CrmCustomer customer = customerMapper.selectById(churn.getCustomerId());
        if (customer != null) {
            customer.setStatus(BankCrmConstants.CUSTOMER_LOST);
            customer.setUpdatedAt(now);
            customerMapper.updateById(customer);
        }

        operationLogService.record(
                "客户流失",
                "确认流失",
                truncate(String.format("确认客户「%s」(%s) 流失并归档原因：%s",
                        churn.getCustomerName(), churn.getCustomerNo(), churn.getLossReason()), 250)
        );
    }

    private CrmCustomerChurn requireChurnWithScope(Long churnId) {
        CrmCustomerChurn churn = churnMapper.selectById(churnId);
        if (churn == null) {
            throw BusinessException.notFound("客户流失记录不存在");
        }
        DataScopeHelper.assertOwnerOrAll(churn.getManagerId(), "客户流失记录");
        return churn;
    }

    private void assertChurnOpen(CrmCustomerChurn churn, String actionLabel) {
        if (Objects.equals(churn.getStatus(), BankCrmConstants.CHURN_CONFIRMED)) {
            throw BusinessException.conflict("该客户已确认流失，不可执行" + actionLabel);
        }
        if (Objects.equals(churn.getStatus(), BankCrmConstants.CHURN_RECOVERED)) {
            throw BusinessException.conflict("该客户已挽回并恢复正常，无需重复执行" + actionLabel);
        }
    }

    private ChurnVO toChurnVO(CrmCustomerChurn entity, CrmCustomer customer, int reprieveCount, LocalDateTime now) {
        ChurnVO vo = new ChurnVO();
        vo.setId(entity.getId());
        vo.setCustomerId(entity.getCustomerId());
        vo.setCustomerNo(entity.getCustomerNo());
        vo.setCustomerName(entity.getCustomerName());
        vo.setManagerId(entity.getManagerId());
        vo.setManagerName(entity.getManagerName());
        vo.setLastOrderTime(entity.getLastOrderTime());
        vo.setWarningTime(entity.getWarningTime());
        vo.setConfirmLossTime(entity.getConfirmLossTime());
        vo.setStatus(entity.getStatus());
        vo.setLossReason(entity.getLossReason());
        vo.setReprieveCount(reprieveCount);
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());

        if (customer != null) {
            vo.setCustomerLevel(customer.getCustomerLevel());
            vo.setCustomerType(customer.getCustomerType());
            vo.setRegion(customer.getRegion());
            vo.setMaskedPhone(PhoneMaskUtil.mask(customer.getPhone()));
            vo.setAumBalance(customer.getAumBalance());
        }

        LocalDateTime baseTime = entity.getLastOrderTime();
        if (baseTime == null && customer != null) {
            baseTime = customer.getLastOrderTime() != null ? customer.getLastOrderTime() : customer.getCreatedAt();
        }
        long days = baseTime != null ? Math.max(0L, ChronoUnit.DAYS.between(baseTime, now)) : 0L;
        vo.setInactiveDays(days);
        if (days >= 240) {
            vo.setRiskLevel("CRITICAL");
        } else if (days >= inactiveDays) {
            vo.setRiskLevel("HIGH");
        } else {
            vo.setRiskLevel("NORMAL");
        }
        return vo;
    }

    private ChurnReprieveVO toReprieveVO(CrmChurnReprieve entity) {
        ChurnReprieveVO vo = new ChurnReprieveVO();
        vo.setId(entity.getId());
        vo.setChurnId(entity.getChurnId());
        vo.setMeasureContent(entity.getMeasureContent());
        vo.setResultFeedback(entity.getResultFeedback());
        vo.setOperatorId(entity.getOperatorId());
        vo.setOperatorName(entity.getOperatorName());
        vo.setCreatedAt(entity.getCreatedAt());
        return vo;
    }

    private String truncate(String text, int maxLen) {
        if (text == null || text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen - 3) + "...";
    }
}
