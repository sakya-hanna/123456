package com.bank.crm.module.marketing.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class DevPlanSaveRequest {

    @NotNull(message = "关联营销机会ID不能为空")
    private Long chanceId;

    @NotNull(message = "计划执行日期不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planDate;

    @NotBlank(message = "开发计划内容不能为空")
    @Size(max = 500, message = "开发计划内容不能超过500个字符")
    private String planItem;

    @Size(max = 500, message = "执行效果反馈不能超过500个字符")
    private String execEffect;

    @Size(max = 50, message = "联系人姓名不能超过50个字符")
    private String contactName;

    @Size(max = 20, message = "联系电话不能超过20个字符")
    private String contactPhone;
}
