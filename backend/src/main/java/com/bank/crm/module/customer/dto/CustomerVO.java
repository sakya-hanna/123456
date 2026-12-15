package com.bank.crm.module.customer.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CustomerVO {

    private Long id;
    private String customerNo;
    private String customerName;
    private String customerType;
    private String region;
    private Long managerId;
    private String managerName;
    private String customerLevel;
    private String contactName;

    /**
     * 列表与详情均返回脱敏手机号
     */
    private String maskedPhone;

    /**
     * 完整明文手机号：列表始终为 null，详情接口在具备 customer:phone:plain 权限时返回
     */
    private String phone;

    private BigDecimal aumBalance;
    private Integer satisfaction;
    private Integer creditRating;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastOrderTime;

    /**
     * 距上次交易（或建档）未活跃天数
     */
    private Long inactiveDays;

    /**
     * 历史业务订单总数（详情接口填充）
     */
    private Long orderCount;

    /**
     * 当前未闭环流失记录 ID 与状态（详情接口填充，辅助前端提示挽留进度）
     */
    private Long activeChurnId;
    private Integer activeChurnStatus;

    private Long sourceChanceId;
    private Integer status;
    private String remark;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;
}
