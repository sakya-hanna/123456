package com.bank.crm.module.marketing.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SaleChanceSaveRequest {

    @NotBlank(message = "潜在客户名称不能为空")
    @Size(max = 80, message = "客户名称长度不能超过80个字符")
    private String customerName;

    @NotBlank(message = "请选择机会来源")
    @Size(max = 50, message = "机会来源长度不能超过50个字符")
    private String chanceSource;

    @Size(max = 50, message = "联系人姓名不能超过50个字符")
    private String contactName;

    @NotBlank(message = "联系电话不能为空")
    @Pattern(regexp = "^[0-9+\\-()\\s]{7,20}$", message = "请输入格式正确的联系电话（7~20位数字或区号）")
    private String phone;

    @NotBlank(message = "机会概要不能为空")
    @Size(max = 150, message = "机会概要长度不能超过150个字符")
    private String summary;

    @NotBlank(message = "请选择拟定客户等级")
    @Size(max = 30, message = "客户等级长度不能超过30个字符")
    private String customerLevel;

    @NotBlank(message = "所在地区不能为空")
    @Size(max = 60, message = "所在地区长度不能超过60个字符")
    private String region;

    @NotNull(message = "预计成功几率不能为空")
    @Min(value = 0, message = "预计成功几率不能小于0")
    @Max(value = 100, message = "预计成功几率不能大于100")
    private Integer successRate;

    @Size(max = 500, message = "机会详细描述不能超过500个字符")
    private String description;

    /**
     * 编辑时可选传入版本号以进行乐观锁校验
     */
    private Integer version;
}
