package com.bank.crm.module.churn.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ChurnConfirmLossRequest {

    @NotBlank(message = "确认流失原因不能为空")
    @Size(max = 500, message = "流失原因长度不能超过500个字符")
    private String lossReason;
}
