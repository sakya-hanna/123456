package com.bank.crm.module.churn.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ChurnVO {

    private Long id;
    private Long customerId;
    private String customerNo;
    private String customerName;

    /**
     * 关联客户画像快照字段，便于按客群等级与资产规模优先挽留高价值客户
     */
    private String customerLevel;
    private String customerType;
    private String region;
    private String maskedPhone;
    private BigDecimal aumBalance;

    private Long managerId;
    private String managerName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastOrderTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime warningTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime confirmLossTime;

    private Integer status;
    private String lossReason;

    /**
     * 距上次交易未活跃天数
     */
    private Long inactiveDays;

    /**
     * 风险分级：CRITICAL(>=240天极危) / HIGH(>=180天高危) / NORMAL
     */
    private String riskLevel;

    /**
     * 已执行暂缓挽留措施次数
     */
    private Integer reprieveCount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;
}
