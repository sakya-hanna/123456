package com.bank.crm.module.auth.controller;

import com.bank.crm.common.Result;
import com.bank.crm.module.auth.dto.ChangePasswordRequest;
import com.bank.crm.module.auth.dto.LoginRequest;
import com.bank.crm.module.auth.dto.LoginResponse;
import com.bank.crm.module.auth.service.AuthService;
import com.bank.crm.security.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "认证管理")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "员工账号登录")
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    @Operation(summary = "获取当前登录用户信息与权限")
    @GetMapping("/me")
    public Result<LoginUser> me() {
        return Result.ok(authService.currentUser());
    }

    @Operation(summary = "修改当前用户密码")
    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(request);
        return Result.ok();
    }
}
