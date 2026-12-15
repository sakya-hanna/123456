package com.bank.crm.module.churn.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ChurnRecoverRequest {

    @Size(max = 255, message = "挽留备注长度不能超过255个字符")
    private String remark;
}
