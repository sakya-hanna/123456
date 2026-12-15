package com.bank.crm.module.system.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 跨模块共享员工/客户经理下拉选项契约 VO（严格对齐 docs/PARALLEL_CONTRACTS.md）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ManagerOptionVO {

    private Long id;
    private String username;
    private String realName;
    private String branchName;
    private String roleCode;
    private String roleName;
}
