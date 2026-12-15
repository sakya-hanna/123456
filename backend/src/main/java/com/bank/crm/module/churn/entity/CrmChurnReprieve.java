package com.bank.crm.module.churn.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("crm_churn_reprieve")
public class CrmChurnReprieve {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long churnId;
    private String measureContent;
    private String resultFeedback;
    private Long operatorId;
    private String operatorName;
    private LocalDateTime createdAt;
}
