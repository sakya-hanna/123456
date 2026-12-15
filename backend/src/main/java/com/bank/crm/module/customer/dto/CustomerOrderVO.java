package com.bank.crm.module.customer.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CustomerOrderVO {

    private Long id;
    private String orderNo;
    private Long customerId;
    private String productType;
    private String productName;
    private BigDecimal amount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime orderTime;

    private String remark;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    /**
     * 本次录单是否已同步累加客户 AUM
     */
    private Boolean aumSynced;

    /**
     * 本次录单是否自动解除了客户的流失预警/暂缓状态
     */
    private Boolean autoRecovered;
}
