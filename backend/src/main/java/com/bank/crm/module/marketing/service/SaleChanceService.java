package com.bank.crm.module.marketing.service;

import com.bank.crm.common.BankCrmConstants;
import com.bank.crm.common.BusinessException;
import com.bank.crm.common.PageResult;
import com.bank.crm.common.PhoneMaskUtil;
import com.bank.crm.module.customer.entity.CrmCustomer;
import com.bank.crm.module.customer.mapper.CrmCustomerMapper;
import com.bank.crm.module.marketing.dto.SaleChanceAssignRequest;
import com.bank.crm.module.marketing.dto.SaleChanceCollisionVO;
import com.bank.crm.module.marketing.dto.SaleChanceSaveRequest;
import com.bank.crm.module.marketing.dto.SaleChanceStatsVO;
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
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SaleChanceService {

    private final CrmSaleChanceMapper saleChanceMapper;
    private final CrmDevPlanMapper devPlanMapper;
    private final CrmCustomerMapper customerMapper;
    private final SysUserMapper sysUserMapper;
    private final OperationLogService operationLogService;

    public PageResult<SaleChanceVO> pageChances(
            String customerName,
            String chanceSource,
            String customerLevel,
            String region,
            Integer assignStatus,
            Integer devStatus,
            int pageNum,
            int pageSize
    ) {
        int safePage = Math.max(pageNum, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 100);

        LambdaQueryWrapper<CrmSaleChance> qw = new LambdaQueryWrapper<>();
        applyChanceDataScope(qw);

        if (StringUtils.hasText(customerName)) {
            qw.like(CrmSaleChance::getCustomerName, customerName.trim());
        }
        if (StringUtils.hasText(chanceSource)) {
            qw.eq(CrmSaleChance::getChanceSource, chanceSource.trim());
        }
        if (StringUtils.hasText(customerLevel)) {
            qw.eq(CrmSaleChance::getCustomerLevel, customerLevel.trim());
        }
        if (StringUtils.hasText(region)) {
            qw.like(CrmSaleChance::getRegion, region.trim());
        }
        if (assignStatus != null) {
            qw.eq(CrmSaleChance::getAssignStatus, assignStatus);
        }
        if (devStatus != null) {
            qw.eq(CrmSaleChance::getDevStatus, devStatus);
        }

        qw.orderByDesc(CrmSaleChance::getCreatedAt).orderByDesc(CrmSaleChance::getId);
        Page<CrmSaleChance> page = saleChanceMapper.selectPage(new Page<>(safePage, safeSize), qw);
        List<SaleChanceVO> records = toVOList(page.getRecords(), false);
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    public SaleChanceStatsVO getStats() {
        LambdaQueryWrapper<CrmSaleChance> qw = new LambdaQueryWrapper<>();
        applyChanceDataScope(qw);
        List<CrmSaleChance> list = saleChanceMapper.selectList(qw);

        long unassigned = list.stream()
                .filter(c -> Objects.equals(c.getAssignStatus(), BankCrmConstants.ASSIGN_UNASSIGNED))
                .count();
        long developing = list.stream()
                .filter(c -> Objects.equals(c.getDevStatus(), BankCrmConstants.DEV_DEVELOPING))
                .count();
        long success = list.stream()
                .filter(c -> Objects.equals(c.getDevStatus(), BankCrmConstants.DEV_SUCCESS))
                .count();
        long failed = list.stream()
                .filter(c -> Objects.equals(c.getDevStatus(), BankCrmConstants.DEV_FAILED))
                .count();
        long highValue = list.stream()
                .filter(c -> !Objects.equals(c.getDevStatus(), BankCrmConstants.DEV_SUCCESS)
                        && !Objects.equals(c.getDevStatus(), BankCrmConstants.DEV_FAILED))
                .filter(this::isHighValueChance)
                .count();

        return SaleChanceStatsVO.builder()
                .totalCount(list.size())
                .unassignedCount(unassigned)
                .developingCount(developing)
                .successCount(success)
                .failedCount(failed)
                .highValueCount(highValue)
                .build();
    }

    public SaleChanceCollisionVO checkCollision(String customerName, String phone, Long excludeId) {
        String cleanName = StringUtils.hasText(customerName) ? customerName.trim() : null;
        String cleanPhone = StringUtils.hasText(phone) ? phone.trim() : null;
        if (cleanName == null && cleanPhone == null) {
            return new SaleChanceCollisionVO(false, Collections.emptyList());
        }

        List<String> warnings = new ArrayList<>();

        LambdaQueryWrapper<CrmCustomer> custQw = new LambdaQueryWrapper<>();
        custQw.and(w -> {
            if (cleanName != null && cleanPhone != null) {
                w.eq(CrmCustomer::getCustomerName, cleanName).or().eq(CrmCustomer::getPhone, cleanPhone);
            } else if (cleanName != null) {
                w.eq(CrmCustomer::getCustomerName, cleanName);
            } else {
                w.eq(CrmCustomer::getPhone, cleanPhone);
            }
        });
        List<CrmCustomer> matchedCustomers = customerMapper.selectList(custQw);
        for (CrmCustomer cust : matchedCustomers) {
            if (warnings.size() >= 3) {
                break;
            }
            warnings.add("正式客户库已建档「" + cust.getCustomerName() + "」（编号："
                    + cust.getCustomerNo() + "，管户经理：" + cust.getManagerName() + "），请核实是否为存量客户增配需求，避免跨支行撞单");
        }

        LambdaQueryWrapper<CrmSaleChance> chanceQw = new LambdaQueryWrapper<>();
        if (excludeId != null) {
            chanceQw.ne(CrmSaleChance::getId, excludeId);
        }
        chanceQw.in(CrmSaleChance::getDevStatus, List.of(BankCrmConstants.DEV_NOT_STARTED, BankCrmConstants.DEV_DEVELOPING));
        chanceQw.and(w -> {
            if (cleanName != null && cleanPhone != null) {
                w.eq(CrmSaleChance::getCustomerName, cleanName).or().eq(CrmSaleChance::getPhone, cleanPhone);
            } else if (cleanName != null) {
                w.eq(CrmSaleChance::getCustomerName, cleanName);
            } else {
                w.eq(CrmSaleChance::getPhone, cleanPhone);
            }
        });
        List<CrmSaleChance> matchedChances = saleChanceMapper.selectList(chanceQw);
        for (CrmSaleChance ch : matchedChances) {
            if (warnings.size() >= 3) {
                break;
            }
            String ownerDesc = StringUtils.hasText(ch.getAssigneeName())
                    ? "跟进经理：" + ch.getAssigneeName()
                    : "录入人：" + ch.getCreatorName() + "（待指派）";
            warnings.add("存在进行中关联商机「" + ch.getCustomerName() + " - " + ch.getSummary() + "」（" + ownerDesc + "）");
        }

        return new SaleChanceCollisionVO(!warnings.isEmpty(), warnings);
    }

    public SaleChanceVO getDetail(Long id) {
        CrmSaleChance chance = requireChance(id);
        DataScopeHelper.assertAnyOwnerOrAll(chance.getCreatorId(), chance.getAssigneeId(), "营销机会");
        return toVOList(List.of(chance), true).get(0);
    }

    @Transactional(rollbackFor = Exception.class)
    public SaleChanceVO createChance(SaleChanceSaveRequest req) {
        validateCustomerLevel(req.getCustomerLevel());
        LoginUser currentUser = AuthContext.require();
        LocalDateTime now = LocalDateTime.now();

        CrmSaleChance entity = new CrmSaleChance();
        entity.setCustomerName(req.getCustomerName().trim());
        entity.setChanceSource(req.getChanceSource().trim());
        entity.setContactName(StringUtils.hasText(req.getContactName()) ? req.getContactName().trim() : null);
        entity.setPhone(req.getPhone().trim());
        entity.setSummary(req.getSummary().trim());
        entity.setCustomerLevel(req.getCustomerLevel().trim());
        entity.setRegion(req.getRegion().trim());
        entity.setSuccessRate(req.getSuccessRate());
        entity.setDescription(StringUtils.hasText(req.getDescription()) ? req.getDescription().trim() : null);
        entity.setCreatorId(currentUser.getUserId());
        entity.setCreatorName(currentUser.getRealName());
        entity.setAssignStatus(BankCrmConstants.ASSIGN_UNASSIGNED);
        entity.setDevStatus(BankCrmConstants.DEV_NOT_STARTED);
        entity.setVersion(0);
        entity.setDeleted(0);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        saleChanceMapper.insert(entity);
        operationLogService.record("营销机会", "新增营销机会",
                "录入潜在客户「" + entity.getCustomerName() + "」商机：" + entity.getSummary());

        return toVOList(List.of(requireChance(entity.getId())), true).get(0);
    }

    @Transactional(rollbackFor = Exception.class)
    public SaleChanceVO updateChance(Long id, SaleChanceSaveRequest req) {
        CrmSaleChance chance = requireChance(id);
        DataScopeHelper.assertAnyOwnerOrAll(chance.getCreatorId(), chance.getAssigneeId(), "营销机会");

        if (Objects.equals(chance.getDevStatus(), BankCrmConstants.DEV_SUCCESS)
                || Objects.equals(chance.getDevStatus(), BankCrmConstants.DEV_FAILED)) {
            throw BusinessException.conflict("该营销机会已归档，禁止编辑");
        }
        validateCustomerLevel(req.getCustomerLevel());

        LocalDateTime now = LocalDateTime.now();
        String newCustomerName = req.getCustomerName().trim();
        String newContactName = StringUtils.hasText(req.getContactName()) ? req.getContactName().trim() : null;
        String newPhone = req.getPhone().trim();
        String newSummary = req.getSummary().trim();

        chance.setCustomerName(newCustomerName);
        chance.setChanceSource(req.getChanceSource().trim());
        chance.setContactName(newContactName);
        chance.setPhone(newPhone);
        chance.setSummary(newSummary);
        chance.setCustomerLevel(req.getCustomerLevel().trim());
        chance.setRegion(req.getRegion().trim());
        chance.setSuccessRate(req.getSuccessRate());
        chance.setDescription(StringUtils.hasText(req.getDescription()) ? req.getDescription().trim() : null);
        chance.setUpdatedAt(now);
        if (req.getVersion() != null) {
            chance.setVersion(req.getVersion());
        }

        int rows = saleChanceMapper.updateById(chance);
        if (rows == 0) {
            throw BusinessException.conflict("该营销机会已被他人并发更新，请刷新后重试");
        }

        // 同步更新关联开发计划中的冗余快照字段
        devPlanMapper.update(null, new LambdaUpdateWrapper<CrmDevPlan>()
                .eq(CrmDevPlan::getChanceId, id)
                .set(CrmDevPlan::getCustomerName, newCustomerName)
                .set(CrmDevPlan::getSummary, newSummary)
                .set(CrmDevPlan::getContactName, newContactName)
                .set(CrmDevPlan::getContactPhone, newPhone)
                .set(CrmDevPlan::getUpdatedAt, now));

        operationLogService.record("营销机会", "编辑营销机会",
                "更新潜在客户「" + newCustomerName + "」商机信息");

        return toVOList(List.of(requireChance(id)), true).get(0);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteChance(Long id) {
        CrmSaleChance chance = requireChance(id);
        DataScopeHelper.assertAnyOwnerOrAll(chance.getCreatorId(), chance.getAssigneeId(), "营销机会");

        if (!Objects.equals(chance.getAssignStatus(), BankCrmConstants.ASSIGN_UNASSIGNED)) {
            throw BusinessException.conflict("仅允许删除未指派的营销机会");
        }

        saleChanceMapper.deleteById(id);
        operationLogService.record("营销机会", "删除营销机会",
                "删除未指派营销机会「" + chance.getCustomerName() + "」（#" + id + "）");
    }

    @Transactional(rollbackFor = Exception.class)
    public SaleChanceVO assignChance(Long id, SaleChanceAssignRequest req) {
        CrmSaleChance chance = requireChance(id);
        if (Objects.equals(chance.getDevStatus(), BankCrmConstants.DEV_SUCCESS)
                || Objects.equals(chance.getDevStatus(), BankCrmConstants.DEV_FAILED)) {
            throw BusinessException.conflict("已归档的营销机会不可执行指派或改派");
        }

        SysUser targetUser = sysUserMapper.selectById(req.getAssigneeId());
        if (targetUser == null || !Objects.equals(targetUser.getStatus(), 1)) {
            throw BusinessException.badRequest("目标指派员工不存在或已被停用");
        }

        LocalDateTime now = LocalDateTime.now();
        CrmSaleChance update = new CrmSaleChance();
        update.setId(id);
        update.setAssigneeId(targetUser.getId());
        update.setAssigneeName(targetUser.getRealName());
        update.setAssignTime(now);
        update.setAssignStatus(BankCrmConstants.ASSIGN_ASSIGNED);
        update.setDevStatus(BankCrmConstants.DEV_DEVELOPING);
        update.setUpdatedAt(now);
        update.setVersion(req.getVersion());

        int updated = saleChanceMapper.updateById(update);
        if (updated == 0) {
            throw BusinessException.conflict("该营销机会已被他人并发指派或更新，请刷新后重试");
        }

        String action = Objects.equals(chance.getAssignStatus(), BankCrmConstants.ASSIGN_ASSIGNED)
                ? "改派负责人" : "指派负责人";
        operationLogService.record("营销机会", action,
                "将「" + chance.getCustomerName() + "」指派给客户经理 " + targetUser.getRealName());

        return toVOList(List.of(requireChance(id)), true).get(0);
    }

    public CrmSaleChance requireChance(Long id) {
        CrmSaleChance chance = saleChanceMapper.selectById(id);
        if (chance == null) {
            throw BusinessException.notFound("营销机会不存在或已被删除");
        }
        return chance;
    }

    public List<SaleChanceVO> toVOList(List<CrmSaleChance> entities, boolean includePlainPhone) {
        if (entities == null || entities.isEmpty()) {
            return Collections.emptyList();
        }
        LoginUser currentUser = AuthContext.require();
        boolean canViewPlainPhone = includePlainPhone && currentUser.hasPermission("customer:phone:plain");

        Set<Long> chanceIds = entities.stream().map(CrmSaleChance::getId).collect(Collectors.toSet());
        Set<Long> convertedIds = entities.stream()
                .map(CrmSaleChance::getConvertedCustomerId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, String> customerNoMap = new HashMap<>();
        if (!convertedIds.isEmpty()) {
            List<CrmCustomer> customers = customerMapper.selectByIds(convertedIds);
            for (CrmCustomer c : customers) {
                customerNoMap.put(c.getId(), c.getCustomerNo());
            }
        }

        Map<Long, List<CrmDevPlan>> planGroup = new HashMap<>();
        if (!chanceIds.isEmpty()) {
            List<CrmDevPlan> plans = devPlanMapper.selectList(
                    new LambdaQueryWrapper<CrmDevPlan>().in(CrmDevPlan::getChanceId, chanceIds));
            planGroup = plans.stream().collect(Collectors.groupingBy(CrmDevPlan::getChanceId));
        }

        List<SaleChanceVO> result = new ArrayList<>(entities.size());
        for (CrmSaleChance entity : entities) {
            SaleChanceVO vo = new SaleChanceVO();
            BeanUtils.copyProperties(entity, vo);
            String masked = PhoneMaskUtil.mask(entity.getPhone());
            vo.setMaskedPhone(masked);
            vo.setPhone(canViewPlainPhone ? entity.getPhone() : masked);
            vo.setHighValue(isHighValueChance(entity));

            if (entity.getConvertedCustomerId() != null) {
                vo.setConvertedCustomerNo(customerNoMap.get(entity.getConvertedCustomerId()));
            }

            List<CrmDevPlan> chancePlans = planGroup.getOrDefault(entity.getId(), Collections.emptyList());
            vo.setDevPlanCount((long) chancePlans.size());
            LocalDate latestDate = chancePlans.stream()
                    .map(CrmDevPlan::getPlanDate)
                    .filter(Objects::nonNull)
                    .max(Comparator.naturalOrder())
                    .orElse(null);
            vo.setLatestPlanDate(latestDate);
            result.add(vo);
        }
        return result;
    }

    private void applyChanceDataScope(LambdaQueryWrapper<CrmSaleChance> qw) {
        if (!DataScopeHelper.isAllScope()) {
            Long uid = DataScopeHelper.currentUserId();
            qw.and(w -> w.eq(CrmSaleChance::getCreatorId, uid)
                    .or()
                    .eq(CrmSaleChance::getAssigneeId, uid));
        }
    }

    private void validateCustomerLevel(String level) {
        if (!StringUtils.hasText(level) || !BankCrmConstants.CUSTOMER_LEVELS.contains(level.trim())) {
            throw BusinessException.badRequest("客户等级不合法，可选值：" + String.join(" / ", BankCrmConstants.CUSTOMER_LEVELS));
        }
    }

    private boolean isHighValueChance(CrmSaleChance chance) {
        String level = chance.getCustomerLevel();
        boolean topLevel = "战略合作伙伴".equals(level) || "大客户".equals(level);
        boolean highRate = chance.getSuccessRate() != null && chance.getSuccessRate() >= 75;
        return topLevel || highRate;
    }
}
