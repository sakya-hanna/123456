package com.bank.crm.module.churn.controller;

import com.bank.crm.common.PageResult;
import com.bank.crm.common.Result;
import com.bank.crm.module.churn.dto.*;
import com.bank.crm.module.churn.service.ChurnService;
import com.bank.crm.security.RequirePermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "客户流失预警与挽留管理")
@RestController
@RequestMapping("/api/v1/churns")
@RequiredArgsConstructor
public class ChurnController {

    private final ChurnService churnService;

    @Operation(summary = "分页多条件查询客户流失预警与流失记录（自动管户隔离）")
    @RequirePermission("churn:manage:view")
    @GetMapping
    public Result<PageResult<ChurnVO>> pageChurns(ChurnQueryRequest request) {
        return Result.ok(churnService.pageChurns(request));
    }

    @Operation(summary = "获取当前数据范围下的客户流失状态统计与风险敞口AUM")
    @RequirePermission("churn:manage:view")
    @GetMapping("/stats")
    public Result<ChurnStatsVO> getStats() {
        return Result.ok(churnService.getStats());
    }

    @Operation(summary = "手动触发一次全行流失预警检测扫描（仅管理员/销售经理可用，幂等）")
    @RequirePermission("churn:manage:view")
    @PostMapping("/scan")
    public Result<ChurnScanResultVO> scan() {
        return Result.ok(churnService.manualScan());
    }

    @Operation(summary = "查询某流失记录下的全部暂缓挽留措施时间轴")
    @RequirePermission("churn:manage:view")
    @GetMapping("/{id}/reprieves")
    public Result<List<ChurnReprieveVO>> listReprieves(@PathVariable Long id) {
        return Result.ok(churnService.listReprieves(id));
    }

    @Operation(summary = "执行暂缓流失：新增挽留措施并自动将预警中状态流转为暂缓流失")
    @RequirePermission("churn:manage:reprieve")
    @PostMapping("/{id}/reprieves")
    public Result<ChurnReprieveVO> addReprieve(@PathVariable Long id,
                                               @Valid @RequestBody ChurnReprieveCreateRequest request) {
        return Result.ok(churnService.addReprieve(id, request));
    }

    @Operation(summary = "挽留成功：解除流失预警并恢复正式客户为正常状态")
    @RequirePermission("churn:manage:reprieve")
    @PostMapping("/{id}/recover")
    public Result<Void> recoverChurn(@PathVariable Long id,
                                     @Valid @RequestBody(required = false) ChurnRecoverRequest request) {
        churnService.recoverChurn(id, request);
        return Result.ok();
    }

    @Operation(summary = "执行确认流失：填报流失原因并同步将客户置为已流失状态")
    @RequirePermission("churn:manage:confirm")
    @PostMapping("/{id}/confirm-loss")
    public Result<Void> confirmLoss(@PathVariable Long id,
                                    @Valid @RequestBody ChurnConfirmLossRequest request) {
        churnService.confirmLoss(id, request);
        return Result.ok();
    }
}
