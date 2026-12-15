package com.bank.crm.module.marketing.service;

import com.bank.crm.common.BankCrmConstants;
import com.bank.crm.common.BusinessException;
import com.bank.crm.common.PageResult;
import com.bank.crm.common.PhoneMaskUtil;
import com.bank.crm.module.customer.entity.CrmCustomer;
import com.bank.crm.module.customer.mapper.CrmCustomerMapper;
import com.bank.crm.module.marketing.dto.DevPlanSaveRequest;
import com.bank.crm.module.marketing.dto.DevPlanUpdateRequest;
import com.bank.crm.module.marketing.dto.DevPlanVO;
import com.bank.crm.module.marketing.dto.SaleChanceArchiveRequest;
import com.bank.crm.module.marketing.dto.SaleChanceVO;
import com.bank.crm.module.marketing.entity.CrmDevPlan;
import com.bank.crm.module.marketing.entity.CrmSaleChance;
import com.bank.crm.module.marketing.mapper.CrmDevPlanMapper;
import com.bank.crm.module.marketing.mapper.CrmSaleChanceMapper;
import com.bank.crm.module.system.entity.SysUser;
import com.bank.crm.module.system.mapper.SysUserMapper;
import com.bank.crm.module.system.service.OperationLogService;
import com.bank.crm.security.AuthContext;
import com.bank.crm.security.DataScopeHelper;
import com.bank.crm.security.LoginUser;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class DevPlanService {

    private static final DateTimeFormatter CUSTOMER_NO_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final List<String> CORPORATE_KEYWORDS = List.of(
            "公司", "集团", "有限", "股份", "企业", "中心", "厂", "商行", "商超", "银行", "合作社", "研究院", "事务所"
    );

    private final CrmSaleChanceMapper saleChanceMapper;
    private final CrmDevPlanMapper devPlanMapper;
    private final CrmCustomerMapper customerMapper;
    private final SysUserMapper sysUserMapper;
    private final SaleChanceService saleChanceService;
    private final OperationLogService operationLogService;

    public PageResult<SaleChanceVO> pageAssignedChances(
            String customerName,
            String summary,
            String contactName,
            Integer devStatus,
            int pageNum,
            int pageSize
    ) {
        int safePage = Math.max(pageNum, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 100);

        LambdaQueryWrapper<CrmSaleChance> qw = new LambdaQueryWrapper<>();
        qw.eq(CrmSaleChance::getAssignStatus, BankCrmConstants.ASSIGN_ASSIGNED);
        if (!DataScopeHelper.isAllScope()) {
            qw.eq(CrmSaleChance::getAssigneeId, DataScopeHelper.currentUserId());
        }

        if (StringUtils.hasText(customerName)) {
            qw.like(CrmSaleChance::getCustomerName, customerName.trim());
        }
        if (StringUtils.hasText(summary)) {
            qw.like(CrmSaleChance::getSummary, summary.trim());
        }
        if (StringUtils.hasText(contactName)) {
            qw.like(CrmSaleChance::getContactName, contactName.trim());
        }
        if (devStatus != null) {
            qw.eq(CrmSaleChance::getDevStatus, devStatus);
        }

        qw.orderByAsc(CrmSaleChance::getDevStatus)
                .orderByDesc(CrmSaleChance::getAssignTime)
                .orderByDesc(CrmSaleChance::getId);

        Page<CrmSaleChance> page = saleChanceMapper.selectPage(new Page<>(safePage, safeSize), qw);
        List<SaleChanceVO> records = saleChanceService.toVOList(page.getRecords(), false);
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    public List<DevPlanVO> listPlansByChance(Long chanceId) {
        if (chanceId == null) {
            throw BusinessException.badRequest("请传入营销机会ID（chanceId）");
        }
        CrmSaleChance chance = saleChanceService.requireChance(chanceId);
        if (!Objects.equals(chance.getAssignStatus(), BankCrmConstants.ASSIGN_ASSIGNED)) {
            throw BusinessException.badRequest("该营销机会尚未指派客户经理");
        }
        DataScopeHelper.assertOwnerOrAll(chance.getAssigneeId(), "客户开发计划");

        List<CrmDevPlan> plans = devPlanMapper.selectList(
                new LambdaQueryWrapper<CrmDevPlan>()
                        .eq(CrmDevPlan::getChanceId, chanceId)
                        .orderByAsc(CrmDevPlan::getPlanDate)
                        .orderByAsc(CrmDevPlan::getId)
        );
        return plans.stream().map(this::toPlanVO).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public DevPlanVO createPlan(DevPlanSaveRequest req) {
        CrmSaleChance chance = saleChanceService.requireChance(req.getChanceId());
        DataScopeHelper.assertOwnerOrAll(chance.getAssigneeId(), "客户开发计划");
        assertDevelopingChance(chance, "新增开发计划");

        LoginUser currentUser = AuthContext.require();
        LocalDateTime now = LocalDateTime.now();

        CrmDevPlan plan = new CrmDevPlan();
        plan.setChanceId(chance.getId());
        plan.setCustomerName(chance.getCustomerName());
        plan.setSummary(chance.getSummary());
        plan.setContactName(StringUtils.hasText(req.getContactName())
                ? req.getContactName().trim() : chance.getContactName());
        plan.setContactPhone(StringUtils.hasText(req.getContactPhone())
                ? req.getContactPhone().trim() : chance.getPhone());
        plan.setPlanDate(req.getPlanDate());
        plan.setPlanItem(req.getPlanItem().trim());
        plan.setExecEffect(StringUtils.hasText(req.getExecEffect()) ? req.getExecEffect().trim() : null);
        plan.setCreatorId(currentUser.getUserId());
        plan.setDeleted(0);
        plan.setCreatedAt(now);
        plan.setUpdatedAt(now);

        devPlanMapper.insert(plan);
        operationLogService.record("开发计划", "新增开发计划",
                "为「" + chance.getCustomerName() + "」新增计划项：" + plan.getPlanItem());

        return toPlanVO(requirePlan(plan.getId()));
    }

    @Transactional(rollbackFor = Exception.class)
    public DevPlanVO updatePlan(Long id, DevPlanUpdateRequest req) {
        CrmDevPlan plan = requirePlan(id);
        CrmSaleChance chance = saleChanceService.requireChance(plan.getChanceId());
        DataScopeHelper.assertOwnerOrAll(chance.getAssigneeId(), "客户开发计划");
        assertDevelopingChance(chance, "修改开发计划");

        plan.setPlanDate(req.getPlanDate());
        plan.setPlanItem(req.getPlanItem().trim());
        plan.setExecEffect(StringUtils.hasText(req.getExecEffect()) ? req.getExecEffect().trim() : null);
        if (req.getContactName() != null) {
            plan.setContactName(StringUtils.hasText(req.getContactName()) ? req.getContactName().trim() : chance.getContactName());
        }
        if (req.getContactPhone() != null) {
            plan.setContactPhone(StringUtils.hasText(req.getContactPhone()) ? req.getContactPhone().trim() : chance.getPhone());
        }
        plan.setUpdatedAt(LocalDateTime.now());

        devPlanMapper.updateById(plan);
        operationLogService.record("开发计划", "维护开发计划与效果",
                "更新「" + chance.getCustomerName() + "」计划项（#" + plan.getId() + "）");

        return toPlanVO(requirePlan(id));
    }

    @Transactional(rollbackFor = Exception.class)
    public void deletePlan(Long id) {
        CrmDevPlan plan = requirePlan(id);
        CrmSaleChance chance = saleChanceService.requireChance(plan.getChanceId());
        DataScopeHelper.assertOwnerOrAll(chance.getAssigneeId(), "客户开发计划");
        assertDevelopingChance(chance, "删除开发计划");

        devPlanMapper.deleteById(id);
        operationLogService.record("开发计划", "删除开发计划",
                "删除「" + chance.getCustomerName() + "」计划项（#" + id + "）");
    }

    @Transactional(rollbackFor = Exception.class)
    public SaleChanceVO archiveChance(Long chanceId, SaleChanceArchiveRequest req) {
        int targetDevStatus = req.resolveTargetDevStatus();
        CrmSaleChance chance = saleChanceService.requireChance(chanceId);
        DataScopeHelper.assertOwnerOrAll(chance.getAssigneeId(), "客户开发计划");

        if (chance.getConvertedCustomerId() != null
                || Objects.equals(chance.getDevStatus(), BankCrmConstants.DEV_SUCCESS)) {
            throw BusinessException.conflict("该营销机会已开发成功并完成转正建档，请勿重复转正");
        }
        if (Objects.equals(chance.getDevStatus(), BankCrmConstants.DEV_FAILED)) {
            throw BusinessException.conflict("该营销机会已归档为开发失败，请勿重复归档");
        }
        if (!Objects.equals(chance.getDevStatus(), BankCrmConstants.DEV_DEVELOPING)
                || chance.getAssigneeId() == null) {
            throw BusinessException.conflict("仅已指派且处于开发中的营销机会可执行归档");
        }

        LocalDateTime now = LocalDateTime.now();

        if (targetDevStatus == BankCrmConstants.DEV_FAILED) {
            if (!StringUtils.hasText(req.getArchiveRemark())) {
                throw BusinessException.badRequest("归档为开发失败时，请填写失败原因备注");
            }
            String remark = req.getArchiveRemark().trim();

            CrmSaleChance update = new CrmSaleChance();
            update.setId(chance.getId());
            update.setDevStatus(BankCrmConstants.DEV_FAILED);
            update.setArchiveRemark(remark);
            update.setUpdatedAt(now);
            update.setVersion(chance.getVersion());

            int rows = saleChanceMapper.updateById(update);
            if (rows == 0) {
                throw BusinessException.conflict("该营销机会状态已被并发更新，请刷新后重试");
            }

            operationLogService.record("开发计划", "开发失败归档",
                    "营销机会「" + chance.getCustomerName() + "」归档为开发失败：" + remark);
        } else {
            Long existingConverted = customerMapper.selectCount(
                    new LambdaQueryWrapper<CrmCustomer>()
                            .eq(CrmCustomer::getSourceChanceId, chance.getId())
            );
            if (existingConverted != null && existingConverted > 0) {
                throw BusinessException.conflict("该营销机会已关联生成正式客户档案，请勿重复转正");
            }

            String customerNo = generateUniqueCustomerNo();
            String managerName = resolveManagerName(chance);
            String remark = StringUtils.hasText(req.getArchiveRemark())
                    ? req.getArchiveRemark().trim()
                    : "营销机会开发成功，自动转正建档";

            CrmCustomer customer = new CrmCustomer();
            customer.setCustomerNo(customerNo);
            customer.setCustomerName(chance.getCustomerName());
            customer.setCustomerType(resolveCustomerType(req.getCustomerType(), chance.getCustomerName()));
            customer.setRegion(chance.getRegion());
            customer.setManagerId(chance.getAssigneeId());
            customer.setManagerName(managerName);
            customer.setCustomerLevel(StringUtils.hasText(chance.getCustomerLevel())
                    ? chance.getCustomerLevel() : "普通客户");
            customer.setContactName(StringUtils.hasText(chance.getContactName())
                    ? chance.getContactName() : chance.getCustomerName());
            customer.setPhone(chance.getPhone());
            customer.setAumBalance(BigDecimal.ZERO);
            customer.setSatisfaction(4);
            customer.setCreditRating(4);
            customer.setLastOrderTime(now);
            customer.setSourceChanceId(chance.getId());
            customer.setStatus(BankCrmConstants.CUSTOMER_NORMAL);
            customer.setRemark(remark);
            customer.setDeleted(0);
            customer.setCreatedAt(now);
            customer.setUpdatedAt(now);

            customerMapper.insert(customer);

            CrmSaleChance update = new CrmSaleChance();
            update.setId(chance.getId());
            update.setDevStatus(BankCrmConstants.DEV_SUCCESS);
            update.setSuccessRate(100);
            update.setConvertedCustomerId(customer.getId());
            update.setArchiveRemark(remark);
            update.setUpdatedAt(now);
            update.setVersion(chance.getVersion());

            int rows = saleChanceMapper.updateById(update);
            if (rows == 0) {
                throw BusinessException.conflict("该营销机会状态已被并发更新，请勿重复转正");
            }

            operationLogService.record("开发计划", "开发成功转正",
                    "营销机会「" + chance.getCustomerName() + "」开发成功，自动建档 " + customerNo);
        }

        return saleChanceService.toVOList(List.of(saleChanceService.requireChance(chanceId)), true).get(0);
    }

    private CrmDevPlan requirePlan(Long id) {
        CrmDevPlan plan = devPlanMapper.selectById(id);
        if (plan == null) {
            throw BusinessException.notFound("客户开发计划项不存在或已被删除");
        }
        return plan;
    }

    private void assertDevelopingChance(CrmSaleChance chance, String actionLabel) {
        if (!Objects.equals(chance.getAssignStatus(), BankCrmConstants.ASSIGN_ASSIGNED)
                || !Objects.equals(chance.getDevStatus(), BankCrmConstants.DEV_DEVELOPING)) {
            throw BusinessException.conflict("仅处于开发中的营销机会可" + actionLabel);
        }
    }

    private DevPlanVO toPlanVO(CrmDevPlan entity) {
        DevPlanVO vo = new DevPlanVO();
        BeanUtils.copyProperties(entity, vo);
        String masked = PhoneMaskUtil.mask(entity.getContactPhone());
        vo.setMaskedContactPhone(masked);
        boolean canPlain = AuthContext.require().hasPermission("customer:phone:plain");
        vo.setContactPhone(canPlain ? entity.getContactPhone() : masked);
        return vo;
    }

    private String resolveManagerName(CrmSaleChance chance) {
        if (StringUtils.hasText(chance.getAssigneeName())) {
            return chance.getAssigneeName();
        }
        SysUser user = sysUserMapper.selectById(chance.getAssigneeId());
        return user != null ? user.getRealName() : "客户经理";
    }

    private String resolveCustomerType(String explicitType, String customerName) {
        if (StringUtils.hasText(explicitType)) {
            String normalized = explicitType.trim().toUpperCase();
            if ("CORPORATE".equals(normalized) || "RETAIL".equals(normalized)) {
                return normalized;
            }
        }
        if (StringUtils.hasText(customerName)) {
            for (String kw : CORPORATE_KEYWORDS) {
                if (customerName.contains(kw)) {
                    return "CORPORATE";
                }
            }
        }
        return "RETAIL";
    }

    private synchronized String generateUniqueCustomerNo() {
        String prefix = "BK" + LocalDate.now().format(CUSTOMER_NO_DATE_FMT);
        List<CrmCustomer> existing = customerMapper.selectList(
                new LambdaQueryWrapper<CrmCustomer>()
                        .select(CrmCustomer::getCustomerNo)
                        .likeRight(CrmCustomer::getCustomerNo, prefix)
                        .orderByDesc(CrmCustomer::getCustomerNo)
        );
        int nextSeq = 1;
        for (CrmCustomer c : existing) {
            String no = c.getCustomerNo();
            if (no != null && no.startsWith(prefix) && no.length() == prefix.length() + 4) {
                String suffix = no.substring(prefix.length());
                if (suffix.chars().allMatch(Character::isDigit)) {
                    nextSeq = Math.max(nextSeq, Integer.parseInt(suffix) + 1);
                }
            }
        }
        if (nextSeq > 9999) {
            nextSeq = ThreadLocalRandom.current().nextInt(1000, 10000);
        }
        return prefix + String.format("%04d", nextSeq);
    }
}
