package com.bank.crm.module.customer.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CustomerOrderCreateRequest {

    @NotBlank(message = "业务类别不能为空")
    private String productType;

    @NotBlank(message = "金融产品名称不能为空")
    @Size(max = 100, message = "金融产品名称长度不能超过100个字符")
    private String productName;

    @NotNull(message = "交易金额不能为空")
    @DecimalMin(value = "0.01", message = "交易金额必须大于0")
    private BigDecimal amount;

    @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
    private LocalDateTime orderTime;

    /**
     * 是否同步累加至客户管理金融资产（AUM）：
     * 若未显式传值，存款/理财/基金保险类默认 true，个人信贷/对公授信类默认 false
     */
    private Boolean syncAum;

    @Size(max = 255, message = "订单备注长度不能超过255个字符")
    private String remark;
}
