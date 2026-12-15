package com.bank.crm.module.churn.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ChurnReprieveCreateRequest {

    @NotBlank(message = "暂缓挽留措施内容不能为空")
    @Size(max = 500, message = "暂缓挽留措施内容长度不能超过500个字符")
    private String measureContent;

    @Size(max = 500, message = "客户反馈与执行效果长度不能超过500个字符")
    private String resultFeedback;
}
