package com.bank.crm.module.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UserUpdateRequest {

    @NotBlank(message = "员工真实姓名不能为空")
    @Size(max = 50, message = "员工姓名长度不能超过 50 个字符")
    private String realName;

    @Size(max = 20, message = "联系电话长度不能超过 20 个字符")
    private String phone;

    @Size(max = 80, message = "所属支行/部门长度不能超过 80 个字符")
    private String branchName;

    @NotNull(message = "必须指定员工角色")
    private Long roleId;

    private Integer status;
}
