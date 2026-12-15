package com.bank.crm.module.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("crm_customer_order")
public class CrmCustomerOrder {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long customerId;
    private String productType;
    private String productName;
    private BigDecimal amount;
    private LocalDateTime orderTime;
    private String remark;
    private LocalDateTime createdAt;
}
