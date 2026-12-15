package com.bank.crm.module.system.dto;

import com.bank.crm.module.system.entity.SysOperationLog;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationLogVO {

    private Long id;
    private Long operatorId;
    private String operatorName;
    private String module;
    private String action;
    private String targetDesc;
    private String ipAddress;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public static OperationLogVO fromEntity(SysOperationLog entity) {
        return OperationLogVO.builder()
                .id(entity.getId())
                .operatorId(entity.getOperatorId())
                .operatorName(entity.getOperatorName())
                .module(entity.getModule())
                .action(entity.getAction())
                .targetDesc(entity.getTargetDesc())
                .ipAddress(entity.getIpAddress())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
