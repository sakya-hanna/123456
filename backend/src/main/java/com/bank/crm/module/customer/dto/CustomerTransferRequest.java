package com.bank.crm.module.customer.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CustomerTransferRequest {

    @NotNull(message = "目标管户客户经理不能为空")
    private Long targetManagerId;

    @Size(max = 200, message = "移交备注不能超过200个字符")
    private String remark;
}
