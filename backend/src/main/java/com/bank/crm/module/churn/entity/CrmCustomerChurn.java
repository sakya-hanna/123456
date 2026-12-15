package com.bank.crm.module.churn.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("crm_customer_churn")
public class CrmCustomerChurn {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long customerId;
    private String customerNo;
    private String customerName;
    private Long managerId;
    private String managerName;
    private LocalDateTime lastOrderTime;
    private LocalDateTime warningTime;
    private LocalDateTime confirmLossTime;
    private Integer status;
    private String lossReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
