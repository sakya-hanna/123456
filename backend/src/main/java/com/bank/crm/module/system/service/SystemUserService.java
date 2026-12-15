package com.bank.crm.module.system.service;

import com.bank.crm.common.BusinessException;
import com.bank.crm.common.PageResult;
import com.bank.crm.common.PhoneMaskUtil;
import com.bank.crm.module.system.dto.ManagerOptionVO;
import com.bank.crm.module.system.dto.ResetPasswordRequest;
import com.bank.crm.module.system.dto.SysUserVO;
import com.bank.crm.module.system.dto.UserCreateRequest;
import com.bank.crm.module.system.dto.UserStatusRequest;
import com.bank.crm.module.system.dto.UserUpdateRequest;
import com.bank.crm.module.system.entity.SysRole;
import com.bank.crm.module.system.entity.SysUser;
import com.bank.crm.module.system.mapper.SysRoleMapper;
import com.bank.crm.module.system.mapper.SysUserMapper;
import com.bank.crm.security.AuthContext;
import com.bank.crm.security.LoginUser;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SystemUserService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final BCryptPasswordEncoder passwordEncoder;
    private final OperationLogService operationLogService;

    public List<ManagerOptionVO> listActiveManagers() {
        AuthContext.require();
        Map<Long, SysRole> roleMap = loadRoleMap();
        List<SysUser> activeUsers = userMapper.selectList(
                new LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getStatus, 1)
                        .orderByAsc(SysUser::getId)
        );
        return activeUsers.stream()
                .map(u -> {
                    SysRole role = roleMap.get(u.getRoleId());
                    return ManagerOptionVO.builder()
                            .id(u.getId())
                            .username(u.getUsername())
                            .realName(u.getRealName())
                            .branchName(u.getBranchName())
                            .roleCode(role != null ? role.getRoleCode() : "")
                            .roleName(role != null ? role.getRoleName() : "未知角色")
                            .build();
                })
                .toList();
    }

    public PageResult<SysUserVO> pageUsers(int pageNum, int pageSize, String keyword, Long roleId, Integer status) {
        LoginUser current = AuthContext.require();
        boolean canSeePlainPhone = current.hasPermission("customer:phone:plain");

        LambdaQueryWrapper<SysUser> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            qw.and(w -> w.like(SysUser::getUsername, kw)
                    .or().like(SysUser::getRealName, kw)
                    .or().like(SysUser::getPhone, kw)
                    .or().like(SysUser::getBranchName, kw));
        }
        if (roleId != null) {
            qw.eq(SysUser::getRoleId, roleId);
        }
        if (status != null) {
            qw.eq(SysUser::getStatus, status);
        }
        qw.orderByAsc(SysUser::getId);

        Page<SysUser> page = userMapper.selectPage(new Page<>(pageNum, pageSize), qw);
        Map<Long, SysRole> roleMap = loadRoleMap();
        List<SysUserVO> voList = page.getRecords().stream()
                .map(u -> toUserVO(u, roleMap.get(u.getRoleId()), canSeePlainPhone))
                .toList();
        return PageResult.of(voList, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Transactional(rollbackFor = Exception.class)
    public SysUserVO createUser(UserCreateRequest req) {
        String username = req.getUsername().trim();
        Long duplicateCount = userMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username)
        );
        if (duplicateCount != null && duplicateCount > 0) {
            throw BusinessException.conflict("登录用户名「" + username + "」已存在，请更换");
        }
        SysRole role = requireRole(req.getRoleId());
        int statusVal = req.getStatus() == null ? 1 : validateStatus(req.getStatus());

        LocalDateTime now = LocalDateTime.now();
        SysUser entity = new SysUser();
        entity.setUsername(username);
        entity.setPasswordHash(passwordEncoder.encode(req.getPassword().trim()));
        entity.setRealName(req.getRealName().trim());
        entity.setPhone(StringUtils.hasText(req.getPhone()) ? req.getPhone().trim() : null);
        entity.setBranchName(StringUtils.hasText(req.getBranchName()) ? req.getBranchName().trim() : "总行营业部");
        entity.setRoleId(role.getId());
        entity.setStatus(statusVal);
        entity.setDeleted(0);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        userMapper.insert(entity);

        operationLogService.record(
                "用户管理",
                "新增员工账号",
                "新增员工「" + entity.getRealName() + "」(" + entity.getUsername() + ")，分配角色：" + role.getRoleName()
        );
        return toUserVO(entity, role, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public SysUserVO updateUser(Long id, UserUpdateRequest req) {
        LoginUser current = AuthContext.require();
        SysUser user = requireUser(id);
        SysRole role = requireRole(req.getRoleId());

        if (Objects.equals(id, current.getUserId())) {
            if (req.getStatus() != null && req.getStatus() == 0) {
                throw BusinessException.badRequest("内控保护：禁止禁用当前登录管理员本人账号");
            }
            if ("ADMIN".equalsIgnoreCase(current.getRoleCode()) && !"ADMIN".equalsIgnoreCase(role.getRoleCode())) {
                throw BusinessException.badRequest("内控保护：禁止降级当前登录管理员本人的角色权限");
            }
        }

        user.setRealName(req.getRealName().trim());
        user.setPhone(StringUtils.hasText(req.getPhone()) ? req.getPhone().trim() : null);
        user.setBranchName(StringUtils.hasText(req.getBranchName()) ? req.getBranchName().trim() : "总行营业部");
        user.setRoleId(role.getId());
        if (req.getStatus() != null) {
            user.setStatus(validateStatus(req.getStatus()));
        }
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);

        operationLogService.record(
                "用户管理",
                "编辑员工账号",
                "更新员工「" + user.getRealName() + "」(" + user.getUsername() + ") 档案及角色为：" + role.getRoleName()
        );
        return toUserVO(user, role, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateUserStatus(Long id, UserStatusRequest req) {
        LoginUser current = AuthContext.require();
        int statusVal = validateStatus(req.getStatus());
        if (Objects.equals(id, current.getUserId()) && statusVal == 0) {
            throw BusinessException.badRequest("内控保护：禁止禁用当前登录管理员本人账号");
        }
        SysUser user = requireUser(id);
        user.setStatus(statusVal);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);

        String action = statusVal == 1 ? "启用员工账号" : "禁用员工账号";
        operationLogService.record(
                "用户管理",
                action,
                action + "：「" + user.getRealName() + "」(" + user.getUsername() + ")"
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long id, ResetPasswordRequest req) {
        SysUser user = requireUser(id);
        user.setPasswordHash(passwordEncoder.encode(req.getNewPassword().trim()));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);

        operationLogService.record(
                "用户管理",
                "重置员工密码",
                "重置员工「" + user.getRealName() + "」(" + user.getUsername() + ") 的登录密码"
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteUser(Long id) {
        LoginUser current = AuthContext.require();
        if (Objects.equals(id, current.getUserId())) {
            throw BusinessException.badRequest("内控保护：禁止删除当前登录管理员本人账号");
        }
        SysUser user = requireUser(id);
        userMapper.deleteById(id);

        operationLogService.record(
                "用户管理",
                "删除员工账号",
                "逻辑注销员工账号：「" + user.getRealName() + "」(" + user.getUsername() + ")"
        );
    }

    private SysUser requireUser(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw BusinessException.notFound("目标员工账号不存在或已被删除");
        }
        return user;
    }

    private SysRole requireRole(Long roleId) {
        SysRole role = roleMapper.selectById(roleId);
        if (role == null) {
            throw BusinessException.badRequest("指定的角色不存在");
        }
        return role;
    }

    private int validateStatus(Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw BusinessException.badRequest("账号状态仅支持 1(启用) 或 0(禁用)");
        }
        return status;
    }

    private Map<Long, SysRole> loadRoleMap() {
        return roleMapper.selectList(null).stream()
                .collect(Collectors.toMap(SysRole::getId, Function.identity(), (a, b) -> a));
    }

    private SysUserVO toUserVO(SysUser u, SysRole role, boolean canSeePlainPhone) {
        String masked = PhoneMaskUtil.mask(u.getPhone());
        return SysUserVO.builder()
                .id(u.getId())
                .username(u.getUsername())
                .realName(u.getRealName())
                .phone(canSeePlainPhone ? (u.getPhone() == null ? "" : u.getPhone()) : masked)
                .phoneMasked(masked)
                .branchName(u.getBranchName())
                .roleId(u.getRoleId())
                .roleCode(role != null ? role.getRoleCode() : "")
                .roleName(role != null ? role.getRoleName() : "未关联角色")
                .dataScope(role != null ? role.getDataScope() : "SELF")
                .status(u.getStatus())
                .createdAt(u.getCreatedAt())
                .updatedAt(u.getUpdatedAt())
                .build();
    }
}
