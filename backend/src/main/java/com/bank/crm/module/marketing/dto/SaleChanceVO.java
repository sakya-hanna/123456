package com.bank.crm.module.marketing.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class SaleChanceVO {

    private Long id;
    private String customerName;
    private String chanceSource;
    private String contactName;
    private String phone;
    private String maskedPhone;
    private String summary;
    private String customerLevel;
    private String region;
    private Integer successRate;
    private String description;
    private Long creatorId;
    private String creatorName;
    private Long assigneeId;
    private String assigneeName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime assignTime;
    private Integer assignStatus;
    private Integer devStatus;
    private String archiveRemark;
    private Long convertedCustomerId;
    private String convertedCustomerNo;
    private Long devPlanCount;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate latestPlanDate;
    private boolean highValue;
    private Integer version;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;
}
