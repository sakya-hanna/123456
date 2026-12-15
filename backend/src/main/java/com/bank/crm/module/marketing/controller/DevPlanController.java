package com.bank.crm.module.marketing.controller;

import com.bank.crm.common.PageResult;
import com.bank.crm.common.Result;
import com.bank.crm.module.marketing.dto.DevPlanSaveRequest;
import com.bank.crm.module.marketing.dto.DevPlanUpdateRequest;
import com.bank.crm.module.marketing.dto.DevPlanVO;
import com.bank.crm.module.marketing.dto.SaleChanceArchiveRequest;
import com.bank.crm.module.marketing.dto.SaleChanceVO;
import com.bank.crm.module.marketing.service.DevPlanService;
import com.bank.crm.security.RequirePermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 银行客户跟进计划维护与商机转正归档 REST 接口
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class DevPlanController {

    private final DevPlanService followUpSvc;

    @GetMapping("/dev-plans/chances")
    @RequirePermission("marketing:plan:manage")
    public Result<PageResult<SaleChanceVO>> queryAssignedOpportunitiesForFollowUp(
            @RequestParam(required = false) String customerName,
            @RequestParam(required = false) String summary,
            @RequestParam(required = false) String contactName,
            @RequestParam(required = false) Integer devStatus,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize
    ) {
        return Result.ok(followUpSvc.pageAssignedChances(
                customerName, summary, contactName, devStatus, pageNum, pageSize
        ));
    }

    @GetMapping("/dev-plans")
    @RequirePermission("marketing:plan:manage")
    public Result<List<DevPlanVO>> queryFollowUpSteps(@RequestParam Long chanceId) {
        return Result.ok(followUpSvc.listPlansByChance(chanceId));
    }

    @PostMapping("/dev-plans")
    @RequirePermission("marketing:plan:manage")
    public Result<DevPlanVO> recordNewFollowUpStep(@Valid @RequestBody DevPlanSaveRequest payload) {
        return Result.ok(followUpSvc.createPlan(payload));
    }

    @PutMapping("/dev-plans/{id}")
    @RequirePermission("marketing:plan:manage")
    public Result<DevPlanVO> reviseFollowUpStepAndOutcome(
            @PathVariable Long id,
            @Valid @RequestBody DevPlanUpdateRequest payload
    ) {
        return Result.ok(followUpSvc.updatePlan(id, payload));
    }

    @DeleteMapping("/dev-plans/{id}")
    @RequirePermission("marketing:plan:manage")
    public Result<Void> discardFollowUpStep(@PathVariable Long id) {
        followUpSvc.deletePlan(id);
        return Result.ok();
    }

    @PostMapping("/sale-chances/{id}/archive")
    @RequirePermission("marketing:plan:manage")
    public Result<SaleChanceVO> finalizeOpportunityOutcome(
            @PathVariable Long id,
            @Valid @RequestBody SaleChanceArchiveRequest payload
    ) {
        return Result.ok(followUpSvc.archiveChance(id, payload));
    }
}
