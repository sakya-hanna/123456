package com.bank.crm.module.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResetPasswordRequest {

    @NotBlank(message = "重置后的新密码不能为空")
    @Size(min = 6, max = 50, message = "新密码长度不能少于 6 位")
    private String newPassword;
}
