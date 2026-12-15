package com.bank.crm.module.marketing.dto;

import com.bank.crm.common.BankCrmConstants;
import com.bank.crm.common.BusinessException;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SaleChanceArchiveRequest {

    /**
     * 归档结果枚举字符串：DEV_SUCCESS 或 DEV_FAILED
     */
    private String archiveResult;

    /**
     * 兼容可选数值型开发状态（2=开发成功，3=开发失败）
     */
    private Integer devStatus;

    @Size(max = 255, message = "归档结论备注不能超过255个字符")
    private String archiveRemark;

    /**
     * 可选指定转正客户类型：RETAIL 或 CORPORATE（未传时按客户名称智能识别）
     */
    private String customerType;

    public int resolveTargetDevStatus() {
        if (archiveResult != null && !archiveResult.isBlank()) {
            String normalized = archiveResult.trim().toUpperCase();
            if ("DEV_SUCCESS".equals(normalized) || "SUCCESS".equals(normalized)) {
                return BankCrmConstants.DEV_SUCCESS;
            }
            if ("DEV_FAILED".equals(normalized) || "FAILED".equals(normalized)) {
                return BankCrmConstants.DEV_FAILED;
            }
            throw BusinessException.badRequest("归档结果仅支持 DEV_SUCCESS 或 DEV_FAILED");
        }
        if (devStatus != null) {
            if (devStatus == BankCrmConstants.DEV_SUCCESS || devStatus == BankCrmConstants.DEV_FAILED) {
                return devStatus;
            }
        }
        throw BusinessException.badRequest("请指定归档结果（DEV_SUCCESS 或 DEV_FAILED）");
    }
}
