package com.bank.crm.module.customer.service;

import com.bank.crm.common.BankCrmConstants;
import com.bank.crm.common.BusinessException;
import com.bank.crm.common.PageResult;
import com.bank.crm.common.PhoneMaskUtil;
import com.bank.crm.module.churn.entity.CrmCustomerChurn;
import com.bank.crm.module.churn.mapper.CrmCustomerChurnMapper;
import com.bank.crm.module.customer.dto.*;
import com.bank.crm.module.customer.entity.CrmCustomer;
import com.bank.crm.module.customer.entity.CrmCustomerOrder;
import com.bank.crm.module.customer.mapper.CrmCustomerMapper;
import com.bank.crm.module.customer.mapper.CrmCustomerOrderMapper;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private static final DateTimeFormatter DATE_COMPACT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Set<String> CUSTOMER_TYPES = Set.of("RETAIL", "CORPORATE");
    private static final Set<String> ASSET_PRODUCT_TYPES = Set.of("定期存款", "稳健理财", "基金保险");

    private final CrmCustomerMapper customerMapper;
    private final CrmCustomerOrderMapper orderMapper;
    private final CrmCustomerChurnMapper churnMapper;
    private final SysUserMapper sysUserMapper;
    private final OperationLogService operationLogService;

    private final Map<String, Integer> customerNoSeqCache = new ConcurrentHashMap<>();
    private final Map<String, Integer> orderNoSeqCache = new ConcurrentHashMap<>();

    public PageResult<CustomerVO> pageCustomers(CustomerQueryRequest req) {
        int pageNum = Math.max(req.getPageNum(), 1);
        int pageSize = Math.min(Math.max(req.getPageSize(), 1), 100);

        LambdaQueryWrapper<CrmCustomer> qw = new LambdaQueryWrapper<>();
        if (!DataScopeHelper.isAllScope()) {
            qw.eq(CrmCustomer::getManagerId, DataScopeHelper.currentUserId());
        } else if (req.getManagerId() != null) {
            qw.eq(CrmCustomer::getManagerId, req.getManagerId());
        }

        if (StringUtils.hasText(req.getCustomerNo())) {
            qw.like(CrmCustomer::getCustomerNo, req.getCustomerNo().trim());
        }
        if (StringUtils.hasText(req.getCustomerName())) {
            qw.like(CrmCustomer::getCustomerName, req.getCustomerName().trim());
        }
        if (StringUtils.hasText(req.getRegion())) {
            qw.like(CrmCustomer::getRegion, req.getRegion().trim());
        }
        if (StringUtils.hasText(req.getCustomerLevel())) {
            qw.eq(CrmCustomer::getCustomerLevel, req.getCustomerLevel().trim());
        }
        if (StringUtils.hasText(req.getCustomerType())) {
            qw.eq(CrmCustomer::getCustomerType, req.getCustomerType().trim().toUpperCase(Locale.ROOT));
        }
        if (req.getStatus() != null) {
            qw.eq(CrmCustomer::getStatus, req.getStatus());
        }

        qw.orderByDesc(CrmCustomer::getId);
        Page<CrmCustomer> page = customerMapper.selectPage(new Page<>(pageNum, pageSize), qw);
        LocalDateTime now = LocalDateTime.now();
        List<CustomerVO> records = page.getRecords().stream()
                .map(c -> toCustomerVO(c, false, now))
                .toList();
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    public CustomerVO getCustomerDetail(Long id) {
        CrmCustomer customer = requireCustomerWithScope(id);
        LoginUser current = AuthContext.require();
        boolean includePlainPhone = current.hasPermission("customer:phone:plain");

        CustomerVO vo = toCustomerVO(customer, includePlainPhone, LocalDateTime.now());
        Long orderCount = orderMapper.selectCount(new LambdaQueryWrapper<CrmCustomerOrder>()
                .eq(CrmCustomerOrder::getCustomerId, id));
        vo.setOrderCount(orderCount != null ? orderCount : 0L);

        List<CrmCustomerChurn> openChurns = churnMapper.selectList(new LambdaQueryWrapper<CrmCustomerChurn>()
                .eq(CrmCustomerChurn::getCustomerId, id)
                .in(CrmCustomerChurn::getStatus, List.of(BankCrmConstants.CHURN_WARNING, BankCrmConstants.CHURN_REPRIEVING))
                .orderByDesc(CrmCustomerChurn::getId));
        if (!openChurns.isEmpty()) {
            vo.setActiveChurnId(openChurns.get(0).getId());
            vo.setActiveChurnStatus(openChurns.get(0).getStatus());
        }
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomerVO createCustomer(CustomerSaveRequest req) {
        String normalizedType = normalizeCustomerType(req.getCustomerType());
        validateCustomerLevel(req.getCustomerLevel());

        LoginUser current = AuthContext.require();
        Long managerId = current.getUserId();
        String managerName = current.getRealName();
        if (current.isAllDataScope() && req.getManagerId() != null) {
            SysUser targetManager = requireActiveUser(req.getManagerId(), "指定的管户客户经理不存在或已禁用");
            managerId = targetManager.getId();
            managerName = targetManager.getRealName();
        }

        LocalDateTime now = LocalDateTime.now();
        CrmCustomer entity = new CrmCustomer();
        entity.setCustomerNo(generateCustomerNo(now.toLocalDate()));
        entity.setCustomerName(req.getCustomerName().trim());
        entity.setCustomerType(normalizedType);
        entity.setRegion(req.getRegion().trim());
        entity.setManagerId(managerId);
        entity.setManagerName(managerName);
        entity.setCustomerLevel(req.getCustomerLevel().trim());
        entity.setContactName(StringUtils.hasText(req.getContactName())
                ? req.getContactName().trim()
                : req.getCustomerName().trim());
        entity.setPhone(req.getPhone().trim());
        entity.setAumBalance(req.getAumBalance() != null ? req.getAumBalance() : BigDecimal.ZERO);
        entity.setSatisfaction(req.getSatisfaction() != null ? req.getSatisfaction() : 4);
        entity.setCreditRating(req.getCreditRating() != null ? req.getCreditRating() : 4);
        entity.setStatus(BankCrmConstants.CUSTOMER_NORMAL);
        entity.setRemark(StringUtils.hasText(req.getRemark()) ? req.getRemark().trim() : null);
        entity.setDeleted(0);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        customerMapper.insert(entity);

        operationLogService.record(
                "客户管理",
                "新增客户",
                String.format("新增正式客户档案「%s」(%s)，管户经理：%s",
                        entity.getCustomerName(), entity.getCustomerNo(), entity.getManagerName())
        );
        return getCustomerDetail(entity.getId());
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomerVO updateCustomer(Long id, CustomerSaveRequest req) {
        CrmCustomer existing = requireCustomerWithScope(id);
        String normalizedType = normalizeCustomerType(req.getCustomerType());
        validateCustomerLevel(req.getCustomerLevel());

        LocalDateTime now = LocalDateTime.now();
        String newCustomerName = req.getCustomerName().trim();
        boolean nameChanged = !Objects.equals(existing.getCustomerName(), newCustomerName);

        existing.setCustomerName(newCustomerName);
        existing.setCustomerType(normalizedType);
        existing.setRegion(req.getRegion().trim());
        existing.setCustomerLevel(req.getCustomerLevel().trim());
        existing.setContactName(StringUtils.hasText(req.getContactName())
                ? req.getContactName().trim()
                : newCustomerName);
        existing.setPhone(req.getPhone().trim());
        if (req.getAumBalance() != null) {
            existing.setAumBalance(req.getAumBalance());
        }
        if (req.getSatisfaction() != null) {
            existing.setSatisfaction(req.getSatisfaction());
        }
        if (req.getCreditRating() != null) {
            existing.setCreditRating(req.getCreditRating());
        }
        existing.setRemark(StringUtils.hasText(req.getRemark()) ? req.getRemark().trim() : null);
        existing.setUpdatedAt(now);

        customerMapper.updateById(existing);

        if (nameChanged) {
            LambdaUpdateWrapper<CrmCustomerChurn> churnUw = new LambdaUpdateWrapper<>();
            churnUw.eq(CrmCustomerChurn::getCustomerId, id)
                    .set(CrmCustomerChurn::getCustomerName, newCustomerName)
                    .set(CrmCustomerChurn::getUpdatedAt, now);
            churnMapper.update(null, churnUw);
        }

        operationLogService.record(
                "客户管理",
                "编辑客户",
                String.format("修改客户档案「%s」(%s)", existing.getCustomerName(), existing.getCustomerNo())
        );
        return getCustomerDetail(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteCustomer(Long id) {
        CrmCustomer existing = requireCustomerWithScope(id);
        customerMapper.deleteById(id);
        operationLogService.record(
                "客户管理",
                "删除客户",
                String.format("逻辑删除客户档案「%s」(%s)", existing.getCustomerName(), existing.getCustomerNo())
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomerVO transferCustomer(Long id, CustomerTransferRequest req) {
        CrmCustomer customer = requireCustomerWithScope(id);
        SysUser targetManager = requireActiveUser(req.getTargetManagerId(), "目标管户客户经理不存在或已禁用");

        if (Objects.equals(customer.getManagerId(), targetManager.getId())) {
            throw BusinessException.badRequest("目标管户客户经理与当前管户经理相同，无需重复移交");
        }

        String oldManagerName = customer.getManagerName();
        LocalDateTime now = LocalDateTime.now();

        customer.setManagerId(targetManager.getId());
        customer.setManagerName(targetManager.getRealName());
        customer.setUpdatedAt(now);
        customerMapper.updateById(customer);

        // 同步更新该客户未闭环（预警中 / 暂缓流失）的流失记录负责人
        LambdaUpdateWrapper<CrmCustomerChurn> churnUw = new LambdaUpdateWrapper<>();
        churnUw.eq(CrmCustomerChurn::getCustomerId, id)
                .in(CrmCustomerChurn::getStatus, List.of(BankCrmConstants.CHURN_WARNING, BankCrmConstants.CHURN_REPRIEVING))
                .set(CrmCustomerChurn::getManagerId, targetManager.getId())
                .set(CrmCustomerChurn::getManagerName, targetManager.getRealName())
                .set(CrmCustomerChurn::getUpdatedAt, now);
        int syncedChurnCount = churnMapper.update(null, churnUw);

        String remarkSuffix = StringUtils.hasText(req.getRemark()) ? "，移交说明：" + req.getRemark().trim() : "";
        String churnSyncSuffix = syncedChurnCount > 0 ? String.format("（同步移交未闭环流失记录 %d 条）", syncedChurnCount) : "";
        operationLogService.record(
                "客户管理",
                "管户移交",
                String.format("将客户「%s」(%s) 由 %s 移交至 %s%s%s",
                        customer.getCustomerName(), customer.getCustomerNo(),
                        oldManagerName, targetManager.getRealName(), churnSyncSuffix, remarkSuffix)
        );
        return getCustomerDetail(id);
    }

    public List<CustomerOrderVO> listOrders(Long customerId) {
        requireCustomerWithScope(customerId);
        List<CrmCustomerOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<CrmCustomerOrder>()
                .eq(CrmCustomerOrder::getCustomerId, customerId)
                .orderByDesc(CrmCustomerOrder::getOrderTime)
                .orderByDesc(CrmCustomerOrder::getId));
        return orders.stream().map(o -> toOrderVO(o, null, null)).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomerOrderVO createOrder(Long customerId, CustomerOrderCreateRequest req) {
        CrmCustomer customer = requireCustomerWithScope(customerId);
        String productType = req.getProductType().trim();
        if (!BankCrmConstants.PRODUCT_TYPES.contains(productType)) {
            throw BusinessException.badRequest("不支持的金融业务类别：" + productType);
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime orderTime = req.getOrderTime() != null ? req.getOrderTime() : now;

        CrmCustomerOrder order = new CrmCustomerOrder();
        order.setOrderNo(generateOrderNo(orderTime.toLocalDate()));
        order.setCustomerId(customerId);
        order.setProductType(productType);
        order.setProductName(req.getProductName().trim());
        order.setAmount(req.getAmount());
        order.setOrderTime(orderTime);
        order.setRemark(StringUtils.hasText(req.getRemark()) ? req.getRemark().trim() : null);
        order.setCreatedAt(now);
        orderMapper.insert(order);

        // 1. 刷新前次下单时间（仅当新单时间晚于原值或原值为空）
        if (customer.getLastOrderTime() == null || orderTime.isAfter(customer.getLastOrderTime())) {
            customer.setLastOrderTime(orderTime);
        }

        // 2. 按业务类别或显式开关同步维护 AUM 金融资产余额
        boolean shouldSyncAum = req.getSyncAum() != null
                ? req.getSyncAum()
                : ASSET_PRODUCT_TYPES.contains(productType);
        if (shouldSyncAum) {
            BigDecimal currentAum = customer.getAumBalance() != null ? customer.getAumBalance() : BigDecimal.ZERO;
            customer.setAumBalance(currentAum.add(req.getAmount()));
        }

        // 3. 联动检查流失预警/暂缓状态：自动标记 CHURN_RECOVERED(3) 并恢复客户 CUSTOMER_NORMAL(1)
        List<CrmCustomerChurn> openChurns = churnMapper.selectList(new LambdaQueryWrapper<CrmCustomerChurn>()
                .eq(CrmCustomerChurn::getCustomerId, customerId)
                .in(CrmCustomerChurn::getStatus, List.of(BankCrmConstants.CHURN_WARNING, BankCrmConstants.CHURN_REPRIEVING)));
        boolean autoRecovered = false;
        if (!openChurns.isEmpty() || Objects.equals(customer.getStatus(), BankCrmConstants.CUSTOMER_WARNING)) {
            for (CrmCustomerChurn openChurn : openChurns) {
                openChurn.setStatus(BankCrmConstants.CHURN_RECOVERED);
                openChurn.setUpdatedAt(now);
                churnMapper.updateById(openChurn);
            }
            customer.setStatus(BankCrmConstants.CUSTOMER_NORMAL);
            autoRecovered = true;
        }

        customer.setUpdatedAt(now);
        customerMapper.updateById(customer);

        operationLogService.record(
                "客户管理",
                "录入业务订单",
                String.format("为客户「%s」(%s) 录入%s订单 %s（%s，金额 ¥%s%s）",
                        customer.getCustomerName(), customer.getCustomerNo(),
                        productType, order.getOrderNo(), order.getProductName(),
                        order.getAmount().toPlainString(),
                        shouldSyncAum ? "，已同步计入AUM" : "")
        );

        if (autoRecovered) {
            operationLogService.record(
                    "客户流失",
                    "新单自动挽回",
                    String.format("客户「%s」(%s) 新增业务订单 %s，系统自动解除流失预警并标记为已挽回",
                            customer.getCustomerName(), customer.getCustomerNo(), order.getOrderNo())
            );
        }

        return toOrderVO(order, shouldSyncAum, autoRecovered);
    }

    private CrmCustomer requireCustomerWithScope(Long id) {
        CrmCustomer customer = customerMapper.selectById(id);
        if (customer == null) {
            throw BusinessException.notFound("客户档案不存在或已被删除");
        }
        DataScopeHelper.assertOwnerOrAll(customer.getManagerId(), "客户档案");
        return customer;
    }

    private SysUser requireActiveUser(Long userId, String errorMsg) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null || !Objects.equals(user.getStatus(), 1)) {
            throw BusinessException.badRequest(errorMsg);
        }
        return user;
    }

    private String normalizeCustomerType(String customerType) {
        if (!StringUtils.hasText(customerType)) {
            return "RETAIL";
        }
        String normalized = customerType.trim().toUpperCase(Locale.ROOT);
        if (!CUSTOMER_TYPES.contains(normalized)) {
            throw BusinessException.badRequest("客户类型仅支持 RETAIL（零售客户）或 CORPORATE（对公客户）");
        }
        return normalized;
    }

    private void validateCustomerLevel(String customerLevel) {
        if (!StringUtils.hasText(customerLevel) || !BankCrmConstants.CUSTOMER_LEVELS.contains(customerLevel.trim())) {
            throw BusinessException.badRequest("非法的客户等级，可选值：" + String.join("/", BankCrmConstants.CUSTOMER_LEVELS));
        }
    }

    private synchronized String generateCustomerNo(LocalDate date) {
        String prefix = "BK" + date.format(DATE_COMPACT);
        int dbMax = customerMapper.selectList(new LambdaQueryWrapper<CrmCustomer>()
                        .likeRight(CrmCustomer::getCustomerNo, prefix)
                        .select(CrmCustomer::getCustomerNo))
                .stream()
                .map(CrmCustomer::getCustomerNo)
                .mapToInt(no -> parseTailSequence(no, prefix.length()))
                .max()
                .orElse(0);
        int cached = customerNoSeqCache.getOrDefault(prefix, 0);
        int next = Math.max(dbMax, cached) + 1;
        customerNoSeqCache.put(prefix, next);
        return String.format("%s%04d", prefix, next);
    }

    private synchronized String generateOrderNo(LocalDate date) {
        String prefix = "ORD" + date.format(DATE_COMPACT);
        int dbMax = orderMapper.selectList(new LambdaQueryWrapper<CrmCustomerOrder>()
                        .likeRight(CrmCustomerOrder::getOrderNo, prefix)
                        .select(CrmCustomerOrder::getOrderNo))
                .stream()
                .map(CrmCustomerOrder::getOrderNo)
                .mapToInt(no -> parseTailSequence(no, prefix.length()))
                .max()
                .orElse(0);
        int cached = orderNoSeqCache.getOrDefault(prefix, 0);
        int next = Math.max(dbMax, cached) + 1;
        orderNoSeqCache.put(prefix, next);
        return String.format("%s%04d", prefix, next);
    }

    private int parseTailSequence(String code, int prefixLen) {
        if (code == null || code.length() <= prefixLen) {
            return 0;
        }
        try {
            return Integer.parseInt(code.substring(prefixLen));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private CustomerVO toCustomerVO(CrmCustomer entity, boolean includePlainPhone, LocalDateTime now) {
        CustomerVO vo = new CustomerVO();
        vo.setId(entity.getId());
        vo.setCustomerNo(entity.getCustomerNo());
        vo.setCustomerName(entity.getCustomerName());
        vo.setCustomerType(entity.getCustomerType());
        vo.setRegion(entity.getRegion());
        vo.setManagerId(entity.getManagerId());
        vo.setManagerName(entity.getManagerName());
        vo.setCustomerLevel(entity.getCustomerLevel());
        vo.setContactName(entity.getContactName());
        vo.setMaskedPhone(PhoneMaskUtil.mask(entity.getPhone()));
        vo.setPhone(includePlainPhone ? entity.getPhone() : null);
        vo.setAumBalance(entity.getAumBalance());
        vo.setSatisfaction(entity.getSatisfaction());
        vo.setCreditRating(entity.getCreditRating());
        vo.setLastOrderTime(entity.getLastOrderTime());
        vo.setInactiveDays(calculateInactiveDays(entity.getLastOrderTime(), entity.getCreatedAt(), now));
        vo.setSourceChanceId(entity.getSourceChanceId());
        vo.setStatus(entity.getStatus());
        vo.setRemark(entity.getRemark());
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());
        return vo;
    }

    private long calculateInactiveDays(LocalDateTime lastOrderTime, LocalDateTime createdAt, LocalDateTime now) {
        LocalDateTime base = lastOrderTime != null ? lastOrderTime : createdAt;
        if (base == null) {
            return 0L;
        }
        return Math.max(0L, ChronoUnit.DAYS.between(base, now));
    }

    private CustomerOrderVO toOrderVO(CrmCustomerOrder entity, Boolean aumSynced, Boolean autoRecovered) {
        CustomerOrderVO vo = new CustomerOrderVO();
        vo.setId(entity.getId());
        vo.setOrderNo(entity.getOrderNo());
        vo.setCustomerId(entity.getCustomerId());
        vo.setProductType(entity.getProductType());
        vo.setProductName(entity.getProductName());
        vo.setAmount(entity.getAmount());
        vo.setOrderTime(entity.getOrderTime());
        vo.setRemark(entity.getRemark());
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setAumSynced(aumSynced);
        vo.setAutoRecovered(autoRecovered);
        return vo;
    }
}
