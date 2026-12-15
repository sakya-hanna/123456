package com.bank.crm.module.customer.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CustomerSaveRequest {

    @NotBlank(message = "客户名称不能为空")
    @Size(max = 80, message = "客户名称长度不能超过80个字符")
    private String customerName;

    /**
     * 客户类型：RETAIL 零售客户 / CORPORATE 对公客户
     */
    private String customerType = "RETAIL";

    @NotBlank(message = "所在地区不能为空")
    @Size(max = 60, message = "所在地区长度不能超过60个字符")
    private String region;

    /**
     * 管户客户经理 ID（仅管理员/销售经理新增时可指定；客户经理默认归属本人）
     */
    private Long managerId;

    @NotBlank(message = "客户等级不能为空")
    private String customerLevel = "普通客户";

    @Size(max = 50, message = "主联系人长度不能超过50个字符")
    private String contactName;

    @NotBlank(message = "联系电话不能为空")
    @Size(max = 20, message = "联系电话长度不能超过20个字符")
    private String phone;

    @DecimalMin(value = "0.00", message = "AUM资产规模不能为负数")
    private BigDecimal aumBalance = BigDecimal.ZERO;

    @Min(value = 1, message = "客户满意度范围为1-5星")
    @Max(value = 5, message = "客户满意度范围为1-5星")
    private Integer satisfaction = 4;

    @Min(value = 1, message = "信用等级范围为1-5星")
    @Max(value = 5, message = "信用等级范围为1-5星")
    private Integer creditRating = 4;

    @Size(max = 500, message = "客户备注长度不能超过500个字符")
    private String remark;
}
