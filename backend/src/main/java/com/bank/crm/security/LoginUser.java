package com.bank.crm.security;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {

    private Long userId;
    private String username;
    private String realName;
    private String branchName;
    private Long roleId;
    private String roleCode;
    private String roleName;
    private String dataScope;
    private Set<String> permissions;

    public boolean hasPermission(String permission) {
        if ("ADMIN".equalsIgnoreCase(roleCode)) {
            return true;
        }
        return permissions != null && permissions.contains(permission);
    }

    public boolean isAllDataScope() {
        return "ALL".equalsIgnoreCase(dataScope) || "ADMIN".equalsIgnoreCase(roleCode);
    }

    public Set<String> safePermissions() {
        return permissions == null ? Collections.emptySet() : permissions;
    }
}
