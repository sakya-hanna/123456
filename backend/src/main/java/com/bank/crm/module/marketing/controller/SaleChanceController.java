package com.bank.crm.module.marketing.controller;

import com.bank.crm.common.PageResult;
import com.bank.crm.common.Result;
import com.bank.crm.module.marketing.dto.SaleChanceAssignRequest;
import com.bank.crm.module.marketing.dto.SaleChanceCollisionVO;
import com.bank.crm.module.marketing.dto.SaleChanceSaveRequest;
import com.bank.crm.module.marketing.dto.SaleChanceStatsVO;
import com.bank.crm.module.marketing.dto.SaleChanceVO;
import com.bank.crm.module.marketing.service.SaleChanceService;
import com.bank.crm.security.RequirePermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 商业银行潜在商机与专人派单 REST 接口
 */
@RestController
@RequestMapping("/api/v1/sale-chances")
@RequiredArgsConstructor
public class SaleChanceController {

    private final SaleChanceService chanceSvc;

    @GetMapping
    @RequirePermission("marketing:chance:view")
    public Result<PageResult<SaleChanceVO>> queryBankOpportunityPage(
            @RequestParam(required = false) String customerName,
            @RequestParam(required = false) String chanceSource,
            @RequestParam(required = false) String customerLevel,
            @RequestParam(required = false) String region,
            @RequestParam(required = false) Integer assignStatus,
            @RequestParam(required = false) Integer devStatus,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize
    ) {
        return Result.ok(chanceSvc.pageChances(
                customerName, chanceSource, customerLevel, region, assignStatus, devStatus, pageNum, pageSize
        ));
    }

    @GetMapping("/stats")
    @RequirePermission("marketing:chance:view")
    public Result<SaleChanceStatsVO> fetchBankOpportunityStats() {
        return Result.ok(chanceSvc.getStats());
    }

    @GetMapping("/check-collision")
    @RequirePermission("marketing:chance:view")
    public Result<SaleChanceCollisionVO> detectBankCustomerCollision(
            @RequestParam(required = false) String customerName,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) Long excludeId
    ) {
        return Result.ok(chanceSvc.checkCollision(customerName, phone, excludeId));
    }

    @GetMapping("/{id}")
    @RequirePermission("marketing:chance:view")
    public Result<SaleChanceVO> inspectBankOpportunity(@PathVariable Long id) {
        return Result.ok(chanceSvc.getDetail(id));
    }

    @PostMapping
    @RequirePermission("marketing:chance:edit")
    public Result<SaleChanceVO> registerBankOpportunity(@Valid @RequestBody SaleChanceSaveRequest payload) {
        return Result.ok(chanceSvc.createChance(payload));
    }

    @PutMapping("/{id}")
    @RequirePermission("marketing:chance:edit")
    public Result<SaleChanceVO> amendBankOpportunity(
            @PathVariable Long id,
            @Valid @RequestBody SaleChanceSaveRequest payload
    ) {
        return Result.ok(chanceSvc.updateChance(id, payload));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("marketing:chance:delete")
    public Result<Void> removeUnassignedOpportunity(@PathVariable Long id) {
        chanceSvc.deleteChance(id);
        return Result.ok();
    }

    @PostMapping("/{id}/assign")
    @RequirePermission("marketing:chance:assign")
    public Result<SaleChanceVO> dispatchRelationshipManager(
            @PathVariable Long id,
            @Valid @RequestBody SaleChanceAssignRequest payload
    ) {
        return Result.ok(chanceSvc.assignChance(id, payload));
    }
}
