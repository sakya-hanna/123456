package com.bank.crm.module.system.controller;

import com.bank.crm.common.PageResult;
import com.bank.crm.common.Result;
import com.bank.crm.module.system.dto.ManagerOptionVO;
import com.bank.crm.module.system.dto.OperationLogVO;
import com.bank.crm.module.system.dto.PermissionGroupVO;
import com.bank.crm.module.system.dto.ResetPasswordRequest;
import com.bank.crm.module.system.dto.RoleSaveRequest;
import com.bank.crm.module.system.dto.SysRoleVO;
import com.bank.crm.module.system.dto.SysUserVO;
import com.bank.crm.module.system.dto.UserCreateRequest;
import com.bank.crm.module.system.dto.UserStatusRequest;
import com.bank.crm.module.system.dto.UserUpdateRequest;
import com.bank.crm.module.system.entity.SysOperationLog;
import com.bank.crm.module.system.service.OperationLogService;
import com.bank.crm.module.system.service.SystemRoleService;
import com.bank.crm.module.system.service.SystemUserService;
import com.bank.crm.security.RequirePermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/system")
@RequiredArgsConstructor
public class SystemController {

    private final SystemUserService systemUserService;
    private final SystemRoleService systemRoleService;
    private final OperationLogService operationLogService;

    @GetMapping("/users/managers")
    public Result<List<ManagerOptionVO>> queryManagers() {
        return Result.ok(systemUserService.listActiveManagers());
    }

    @GetMapping("/users")
    @RequirePermission("system:user")
    public Result<PageResult<SysUserVO>> queryUserPage(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long roleId,
            @RequestParam(required = false) Integer status) {
        return Result.ok(systemUserService.pageUsers(pageNum, pageSize, keyword, roleId, status));
    }

    @PostMapping("/users")
    @RequirePermission("system:user")
    public Result<SysUserVO> addEmployee(@Valid @RequestBody UserCreateRequest req) {
        return Result.ok(systemUserService.createUser(req));
    }

    @PutMapping("/users/{id}")
    @RequirePermission("system:user")
    public Result<SysUserVO> modifyEmployee(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest req) {
        return Result.ok(systemUserService.updateUser(id, req));
    }

    @PutMapping("/users/{id}/status")
    @RequirePermission("system:user")
    public Result<Void> toggleEmployeeStatus(@PathVariable Long id, @Valid @RequestBody UserStatusRequest req) {
        systemUserService.updateUserStatus(id, req);
        return Result.ok();
    }

    @PutMapping("/users/{id}/reset-password")
    @RequirePermission("system:user")
    public Result<Void> resetEmployeePwd(@PathVariable Long id, @Valid @RequestBody ResetPasswordRequest req) {
        systemUserService.resetPassword(id, req);
        return Result.ok();
    }

    @DeleteMapping("/users/{id}")
    @RequirePermission("system:user")
    public Result<Void> removeEmployee(@PathVariable Long id) {
        systemUserService.deleteUser(id);
        return Result.ok();
    }

    @GetMapping("/roles")
    @RequirePermission("system:role")
    public Result<List<SysRoleVO>> queryRoles() {
        return Result.ok(systemRoleService.listRoles());
    }

    @GetMapping("/roles/permission-dict")
    @RequirePermission("system:role")
    public Result<List<PermissionGroupVO>> queryPermissionDict() {
        return Result.ok(systemRoleService.getPermissionDictionary());
    }

    @PostMapping("/roles")
    @RequirePermission("system:role")
    public Result<SysRoleVO> addRole(@Valid @RequestBody RoleSaveRequest req) {
        return Result.ok(systemRoleService.createRole(req));
    }

    @PutMapping("/roles/{id}")
    @RequirePermission("system:role")
    public Result<SysRoleVO> modifyRole(@PathVariable Long id, @Valid @RequestBody RoleSaveRequest req) {
        return Result.ok(systemRoleService.updateRole(id, req));
    }

    @DeleteMapping("/roles/{id}")
    @RequirePermission("system:role")
    public Result<Void> removeRole(@PathVariable Long id) {
        systemRoleService.deleteRole(id);
        return Result.ok();
    }

    @GetMapping("/logs")
    @RequirePermission("system:log")
    public Result<PageResult<OperationLogVO>> queryAuditLogs(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String keyword) {
        PageResult<SysOperationLog> raw = operationLogService.pageLogs(pageNum, pageSize, module, keyword);
        List<OperationLogVO> records = raw.getRecords().stream()
                .map(OperationLogVO::fromEntity)
                .toList();
        return Result.ok(PageResult.of(records, raw.getTotal(), raw.getPageNum(), raw.getPageSize()));
    }
}
