package com.bank.crm.module.system.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UserStatusRequest {

    @NotNull(message = "账号状态不能为空")
    private Integer status;
}
