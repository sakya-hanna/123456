package com.bank.crm.module.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class RoleSaveRequest {

    @Size(max = 32, message = "角色编码长度不能超过 32 个字符")
    private String roleCode;

    @NotBlank(message = "角色名称不能为空")
    @Size(max = 50, message = "角色名称长度不能超过 50 个字符")
    private String roleName;

    @NotBlank(message = "数据权限范围不能为空")
    private String dataScope;

    private List<String> permissions;

    @Size(max = 200, message = "角色职责说明不能超过 200 个字符")
    private String remark;
}
