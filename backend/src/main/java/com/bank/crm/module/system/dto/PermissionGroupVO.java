package com.bank.crm.module.system.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 按业务模块分组的中英文功能权限字典视图对象
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PermissionGroupVO {

    private String groupCode;
    private String groupName;
    private String groupNameEn;
    private List<PermissionItemVO> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PermissionItemVO {
        private String code;
        private String label;
        private String labelEn;
        private String description;
    }
}
