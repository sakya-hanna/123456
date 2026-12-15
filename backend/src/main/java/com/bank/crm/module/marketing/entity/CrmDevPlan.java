package com.bank.crm.module.marketing.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("crm_dev_plan")
public class CrmDevPlan {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long chanceId;
    private String customerName;
    private String summary;
    private String contactName;
    private String contactPhone;
    private LocalDate planDate;
    private String planItem;
    private String execEffect;
    private Long creatorId;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
