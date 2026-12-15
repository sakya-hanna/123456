package com.bank.crm.module.dashboard.controller;

import com.bank.crm.common.Result;
import com.bank.crm.module.dashboard.dto.DashboardOverviewVO;
import com.bank.crm.module.dashboard.service.DashboardService;
import com.bank.crm.security.RequirePermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "经营数据看板", description = "首页多维 KPI 与 ECharts 可视化聚合统计")
@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "获取首页经营看板全量统计数据（自动按当前角色数据范围 ALL/SELF 隔离）")
    @GetMapping("/overview")
    @RequirePermission("dashboard:view")
    public Result<DashboardOverviewVO> overview() {
        return Result.ok(dashboardService.getOverview());
    }
}
