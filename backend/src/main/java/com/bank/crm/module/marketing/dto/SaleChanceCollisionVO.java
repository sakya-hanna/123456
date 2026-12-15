package com.bank.crm.module.marketing.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SaleChanceCollisionVO {

    private boolean hasCollision;
    private List<String> warnings;
}
