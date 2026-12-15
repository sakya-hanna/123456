package com.bank.crm.module.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("crm_customer")
public class CrmCustomer {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String customerNo;
    private String customerName;
    private String customerType;
    private String region;
    private Long managerId;
    private String managerName;
    private String customerLevel;
    private String contactName;
    private String phone;
    private BigDecimal aumBalance;
    private Integer satisfaction;
    private Integer creditRating;
    private LocalDateTime lastOrderTime;
    private Long sourceChanceId;
    private Integer status;
    private String remark;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
