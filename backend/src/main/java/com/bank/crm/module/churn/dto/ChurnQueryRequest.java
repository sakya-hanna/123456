package com.bank.crm.module.churn.dto;

import lombok.Data;

@Data
public class ChurnQueryRequest {

    private String customerName;
    private String managerName;
    private Long managerId;
    private Integer status;
    private int pageNum = 1;
    private int pageSize = 10;
}
