package com.bank.crm.security;

import com.bank.crm.common.BusinessException;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class PermissionAspect {

    @Before("@annotation(requirePermission)")
    public void checkPermission(RequirePermission requirePermission) {
        LoginUser current = AuthContext.require();
        if (!current.hasPermission(requirePermission.value())) {
            throw BusinessException.forbidden("无权执行该操作，缺少权限：" + requirePermission.value());
        }
    }
}
