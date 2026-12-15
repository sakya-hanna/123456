package com.bank.crm.security;

import com.bank.crm.common.BusinessException;

import java.util.Objects;

public final class DataScopeHelper {

    private DataScopeHelper() {
    }

    public static boolean isAllScope() {
        return AuthContext.require().isAllDataScope();
    }

    public static Long currentUserId() {
        return AuthContext.require().getUserId();
    }

    public static void assertOwnerOrAll(Long ownerUserId, String resourceLabel) {
        LoginUser user = AuthContext.require();
        if (user.isAllDataScope()) {
            return;
        }
        if (!Objects.equals(ownerUserId, user.getUserId())) {
            throw BusinessException.forbidden("数据权限受限：无权访问他人管户的" + resourceLabel);
        }
    }

    public static void assertAnyOwnerOrAll(Long creatorId, Long assigneeId, String resourceLabel) {
        LoginUser user = AuthContext.require();
        if (user.isAllDataScope()) {
            return;
        }
        if (!Objects.equals(creatorId, user.getUserId()) && !Objects.equals(assigneeId, user.getUserId())) {
            throw BusinessException.forbidden("数据权限受限：无权访问他人管户的" + resourceLabel);
        }
    }
}
