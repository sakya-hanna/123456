package com.bank.crm.module.customer.dto;

import lombok.Data;

@Data
public class CustomerQueryRequest {

    private String customerNo;
    private String customerName;
    private String region;
    private Long managerId;
    private String customerLevel;
    private String customerType;
    private Integer status;
    private int pageNum = 1;
    private int pageSize = 10;
}
