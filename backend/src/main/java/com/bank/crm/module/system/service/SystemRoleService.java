package com.bank.crm.module.system.service;

import com.bank.crm.common.BankCrmConstants;
import com.bank.crm.common.BusinessException;
import com.bank.crm.module.system.dto.PermissionGroupVO;
import com.bank.crm.module.system.dto.PermissionGroupVO.PermissionItemVO;
import com.bank.crm.module.system.dto.RoleSaveRequest;
import com.bank.crm.module.system.dto.SysRoleVO;
import com.bank.crm.module.system.entity.SysRole;
import com.bank.crm.module.system.entity.SysUser;
import com.bank.crm.module.system.mapper.SysRoleMapper;
import com.bank.crm.module.system.mapper.SysUserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SystemRoleService {

    private static final Set<String> VALID_SCOPES = Set.of("ALL", "SELF");
    private static final Set<String> KNOWN_PERMS = new LinkedHashSet<>(BankCrmConstants.ALL_PERMISSIONS);

    private final SysRoleMapper roleMapper;
    private final SysUserMapper userMapper;
    private final ObjectMapper objectMapper;
    private final OperationLogService operationLogService;

    public List<SysRoleVO> listRoles() {
        List<SysRole> roles = roleMapper.selectList(
                new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getId)
        );
        Map<Long, Long> roleUserCounts = userMapper.selectList(null).stream()
                .filter(u -> u.getRoleId() != null)
                .collect(Collectors.groupingBy(SysUser::getRoleId, Collectors.counting()));

        return roles.stream()
                .map(r -> toRoleVO(r, roleUserCounts.getOrDefault(r.getId(), 0L)))
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public SysRoleVO createRole(RoleSaveRequest req) {
        if (!StringUtils.hasText(req.getRoleCode())) {
            throw BusinessException.badRequest("角色编码不能为空");
        }
        String code = req.getRoleCode().trim().toUpperCase(Locale.ROOT);
        Long existing = roleMapper.selectCount(
                new LambdaQueryWrapper<SysRole>().eq(SysRole::getRoleCode, code)
        );
        if (existing != null && existing > 0) {
            throw BusinessException.conflict("角色编码「" + code + "」已存在");
        }
        String scope = normalizeDataScope(req.getDataScope());
        List<String> cleanPerms = normalizePermissions(req.getPermissions());

        LocalDateTime now = LocalDateTime.now();
        SysRole role = new SysRole();
        role.setRoleCode(code);
        role.setRoleName(req.getRoleName().trim());
        role.setDataScope(scope);
        role.setPermissions(writePermissionsJson(cleanPerms));
        role.setRemark(StringUtils.hasText(req.getRemark()) ? req.getRemark().trim() : null);
        role.setCreatedAt(now);
        role.setUpdatedAt(now);
        roleMapper.insert(role);

        operationLogService.record(
                "权限管理",
                "新增系统角色",
                "创建角色「" + role.getRoleName() + "」(" + role.getRoleCode() + ")，数据范围：" + scope
        );
        return toRoleVO(role, 0L);
    }

    @Transactional(rollbackFor = Exception.class)
    public SysRoleVO updateRole(Long id, RoleSaveRequest req) {
        SysRole role = requireRole(id);
        String scope = normalizeDataScope(req.getDataScope());
        List<String> cleanPerms = normalizePermissions(req.getPermissions());

        if ("ADMIN".equalsIgnoreCase(role.getRoleCode())) {
            if (!"ALL".equals(scope)) {
                throw BusinessException.badRequest("内置 ADMIN 角色的数据范围必须保持为 ALL");
            }
            Set<String> merged = new LinkedHashSet<>(cleanPerms);
            merged.addAll(BankCrmConstants.ALL_PERMISSIONS);
            cleanPerms = new ArrayList<>(merged);
        } else if (StringUtils.hasText(req.getRoleCode())) {
            String newCode = req.getRoleCode().trim().toUpperCase(Locale.ROOT);
            if (!newCode.equalsIgnoreCase(role.getRoleCode())) {
                Long dup = roleMapper.selectCount(
                        new LambdaQueryWrapper<SysRole>().eq(SysRole::getRoleCode, newCode)
                );
                if (dup != null && dup > 0) {
                    throw BusinessException.conflict("角色编码「" + newCode + "」已被其他角色占用");
                }
                role.setRoleCode(newCode);
            }
        }

        role.setRoleName(req.getRoleName().trim());
        role.setDataScope(scope);
        role.setPermissions(writePermissionsJson(cleanPerms));
        role.setRemark(StringUtils.hasText(req.getRemark()) ? req.getRemark().trim() : null);
        role.setUpdatedAt(LocalDateTime.now());
        roleMapper.updateById(role);

        Long boundCount = userMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getRoleId, role.getId())
        );
        operationLogService.record(
                "权限管理",
                "调整角色权限",
                "更新角色「" + role.getRoleName() + "」(" + role.getRoleCode() + ") 权限配置，数据范围：" + scope + "，权限项数：" + cleanPerms.size()
        );
        return toRoleVO(role, boundCount == null ? 0L : boundCount);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteRole(Long id) {
        SysRole role = requireRole(id);
        if ("ADMIN".equalsIgnoreCase(role.getRoleCode())) {
            throw BusinessException.badRequest("内控保护：禁止删除系统内置 ADMIN 管理员角色");
        }
        Long boundUsers = userMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getRoleId, id)
        );
        if (boundUsers != null && boundUsers > 0) {
            throw BusinessException.conflict("该角色当前仍绑定 " + boundUsers + " 名员工，请先调整员工角色后再删除");
        }
        try {
            roleMapper.deleteById(id);
        } catch (DataIntegrityViolationException ex) {
            throw BusinessException.conflict("该角色存在历史注销员工引用记录，出于审计留痕完整性禁止删除");
        }
        operationLogService.record(
                "权限管理",
                "删除系统角色",
                "删除自定义角色「" + role.getRoleName() + "」(" + role.getRoleCode() + ")"
        );
    }

    public List<PermissionGroupVO> getPermissionDictionary() {
        return List.of(
                PermissionGroupVO.builder()
                        .groupCode("dashboard")
                        .groupName("经营驾驶舱")
                        .groupNameEn("Executive Cockpit")
                        .items(List.of(
                                new PermissionItemVO("dashboard:view", "经营数据看板总览", "View Executive Dashboard", "查看首页 KPI 指标与 ECharts 可视化图表")
                        ))
                        .build(),
                PermissionGroupVO.builder()
                        .groupCode("marketing")
                        .groupName("营销机会与开发")
                        .groupNameEn("Marketing & Development")
                        .items(List.of(
                                new PermissionItemVO("marketing:chance:view", "营销机会查询", "View Sale Opportunities", "浏览与检索银行潜在营销线索"),
                                new PermissionItemVO("marketing:chance:edit", "营销机会录入与维护", "Create & Edit Opportunities", "新增或修改营销商机基础信息"),
                                new PermissionItemVO("marketing:chance:delete", "未指派机会删除", "Delete Unassigned Opportunities", "删除尚未进入指派开发环节的线索"),
                                new PermissionItemVO("marketing:chance:assign", "专人指派与改派", "Assign Account Manager", "向客户经理分派或改派营销商机"),
                                new PermissionItemVO("marketing:plan:manage", "客户开发计划与归档", "Manage Dev Plans & Archive", "记录跟进计划效果并执行转正或失败归档")
                        ))
                        .build(),
                PermissionGroupVO.builder()
                        .groupCode("customer")
                        .groupName("客户档案与业务")
                        .groupNameEn("Customer & Banking Orders")
                        .items(List.of(
                                new PermissionItemVO("customer:info:manage", "正式客户与业务单管理", "Manage Customers & Orders", "维护存量客户档案并登记存款/理财/授信订单"),
                                new PermissionItemVO("customer:info:transfer", "管户移交与档案删除", "Transfer & Remove Customers", "执行跨客户经理管户移交或删除档案"),
                                new PermissionItemVO("customer:phone:plain", "查看明文联系电话", "View Unmasked Phone Number", "合规授权下查看客户及员工完整手机号")
                        ))
                        .build(),
                PermissionGroupVO.builder()
                        .groupCode("churn")
                        .groupName("客户流失风控")
                        .groupNameEn("Churn Warning & Retention")
                        .items(List.of(
                                new PermissionItemVO("churn:manage:view", "流失池查看与预警扫描", "View & Scan Churn Pool", "查看流失预警池并执行超期未交易客户检测"),
                                new PermissionItemVO("churn:manage:reprieve", "暂缓流失与挽回恢复", "Reprieve & Recover", "录入客户挽留措施或确认挽回恢复正常"),
                                new PermissionItemVO("churn:manage:confirm", "确认客户流失归档", "Confirm Customer Churn", "填报正式流失原因并同步更新客户状态")
                        ))
                        .build(),
                PermissionGroupVO.builder()
                        .groupCode("system")
                        .groupName("系统与内控审计")
                        .groupNameEn("System & Internal Audit")
                        .items(List.of(
                                new PermissionItemVO("system:user", "员工账号管理", "Employee Account Admin", "维护行内员工账号、支行归属、启停与密码重置"),
                                new PermissionItemVO("system:role", "角色与数据范围配置", "Role & Data Scope Config", "配置角色功能权限矩阵及全行/管户数据范围"),
                                new PermissionItemVO("system:log", "操作审计日志查阅", "Audit Trail Inspection", "检索全系统关键业务与权限变更留痕记录")
                        ))
                        .build()
        );
    }

    private SysRole requireRole(Long id) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw BusinessException.notFound("目标角色不存在");
        }
        return role;
    }

    private String normalizeDataScope(String rawScope) {
        if (!StringUtils.hasText(rawScope)) {
            throw BusinessException.badRequest("数据权限范围仅支持 ALL 或 SELF");
        }
        String normalized = rawScope.trim().toUpperCase(Locale.ROOT);
        if (!VALID_SCOPES.contains(normalized)) {
            throw BusinessException.badRequest("非法的数据权限范围「" + rawScope + "」，仅允许 ALL 或 SELF");
        }
        return normalized;
    }

    private List<String> normalizePermissions(List<String> rawPerms) {
        if (rawPerms == null || rawPerms.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> deduped = new LinkedHashSet<>();
        for (String item : rawPerms) {
            if (!StringUtils.hasText(item)) {
                continue;
            }
            String code = item.trim();
            if (!KNOWN_PERMS.contains(code)) {
                throw BusinessException.badRequest("未知的功能权限编码：" + code);
            }
            deduped.add(code);
        }
        return new ArrayList<>(deduped);
    }

    private List<String> readPermissionsJson(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    private String writePermissionsJson(List<String> perms) {
        try {
            return objectMapper.writeValueAsString(perms == null ? Collections.emptyList() : perms);
        } catch (Exception ex) {
            return "[]";
        }
    }

    private SysRoleVO toRoleVO(SysRole role, long userCount) {
        return SysRoleVO.builder()
                .id(role.getId())
                .roleCode(role.getRoleCode())
                .roleName(role.getRoleName())
                .dataScope(role.getDataScope())
                .permissions(readPermissionsJson(role.getPermissions()))
                .remark(role.getRemark())
                .userCount(userCount)
                .builtIn("ADMIN".equalsIgnoreCase(role.getRoleCode()))
                .createdAt(role.getCreatedAt())
                .updatedAt(role.getUpdatedAt())
                .build();
    }
}
