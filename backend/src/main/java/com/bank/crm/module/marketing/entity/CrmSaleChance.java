package com.bank.crm.module.marketing.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("crm_sale_chance")
public class CrmSaleChance {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String customerName;
    private String chanceSource;
    private String contactName;
    private String phone;
    private String summary;
    private String customerLevel;
    private String region;
    private Integer successRate;
    private String description;
    private Long creatorId;
    private String creatorName;
    private Long assigneeId;
    private String assigneeName;
    private LocalDateTime assignTime;
    private Integer assignStatus;
    private Integer devStatus;
    private String archiveRemark;
    private Long convertedCustomerId;
    @Version
    private Integer version;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
