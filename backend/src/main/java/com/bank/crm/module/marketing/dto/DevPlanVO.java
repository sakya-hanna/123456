package com.bank.crm.module.marketing.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class DevPlanVO {

    private Long id;
    private Long chanceId;
    private String customerName;
    private String summary;
    private String contactName;
    private String contactPhone;
    private String maskedContactPhone;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planDate;
    private String planItem;
    private String execEffect;
    private Long creatorId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;
}
