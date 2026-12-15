package com.bank.crm.module.auth.service;

import com.bank.crm.common.BusinessException;
import com.bank.crm.module.auth.dto.ChangePasswordRequest;
import com.bank.crm.module.auth.dto.LoginRequest;
import com.bank.crm.module.auth.dto.LoginResponse;
import com.bank.crm.module.system.entity.SysRole;
import com.bank.crm.module.system.entity.SysUser;
import com.bank.crm.module.system.mapper.SysRoleMapper;
import com.bank.crm.module.system.mapper.SysUserMapper;
import com.bank.crm.module.system.service.OperationLogService;
import com.bank.crm.security.AuthContext;
import com.bank.crm.security.JwtUtil;
import com.bank.crm.security.LoginUser;
import com.bank.crm.security.LoginUserLoader;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AuthService implements LoginUserLoader {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;
    private final OperationLogService operationLogService;

    public LoginResponse login(LoginRequest request) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.getUsername().trim()));
        if (user == null || !Integer.valueOf(1).equals(user.getStatus())) {
            throw BusinessException.unauthorized("用户名或密码错误，或账号已被禁用");
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw BusinessException.unauthorized("用户名或密码错误");
        }
        LoginUser loginUser = buildLoginUser(user);
        String token = jwtUtil.generateToken(loginUser);
        AuthContext.set(loginUser);
        try {
            operationLogService.record("系统认证", "用户登录", "员工 " + user.getRealName() + "(" + user.getUsername() + ") 登录系统");
        } finally {
            AuthContext.clear();
        }
        return new LoginResponse(token, loginUser);
    }

    @Override
    public LoginUser loadActiveUserById(Long userId) {
        if (userId == null) {
            return null;
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null || !Integer.valueOf(1).equals(user.getStatus())) {
            return null;
        }
        return buildLoginUser(user);
    }

    public LoginUser currentUser() {
        return AuthContext.require();
    }

    public void changePassword(ChangePasswordRequest request) {
        LoginUser current = AuthContext.require();
        SysUser user = userMapper.selectById(current.getUserId());
        if (user == null) {
            throw BusinessException.notFound("用户不存在");
        }
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPasswordHash())) {
            throw BusinessException.badRequest("原密码不正确");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        operationLogService.record("系统认证", "修改密码", "员工 " + user.getRealName() + " 修改了登录密码");
    }

    private LoginUser buildLoginUser(SysUser user) {
        SysRole role = roleMapper.selectById(user.getRoleId());
        if (role == null) {
            throw BusinessException.forbidden("当前账号未配置有效角色");
        }
        return LoginUser.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .branchName(user.getBranchName())
                .roleId(role.getId())
                .roleCode(role.getRoleCode())
                .roleName(role.getRoleName())
                .dataScope(role.getDataScope())
                .permissions(parsePermissions(role.getPermissions()))
                .build();
    }

    private Set<String> parsePermissions(String permissionsJson) {
        if (permissionsJson == null || permissionsJson.isBlank()) {
            return Collections.emptySet();
        }
        try {
            List<String> list = objectMapper.readValue(permissionsJson, new TypeReference<>() {});
            return new LinkedHashSet<>(list);
        } catch (Exception ex) {
            return Collections.emptySet();
        }
    }
}
