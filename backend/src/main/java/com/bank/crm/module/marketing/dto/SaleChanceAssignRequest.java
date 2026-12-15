package com.bank.crm.module.marketing.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SaleChanceAssignRequest {

    @NotNull(message = "请选择指派客户经理")
    private Long assigneeId;

    @NotNull(message = "缺少乐观锁版本号，请刷新后重试")
    private Integer version;
}
