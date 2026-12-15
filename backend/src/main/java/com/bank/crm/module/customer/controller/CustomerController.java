package com.bank.crm.module.customer.controller;

import com.bank.crm.common.PageResult;
import com.bank.crm.common.Result;
import com.bank.crm.module.customer.dto.*;
import com.bank.crm.module.customer.service.CustomerService;
import com.bank.crm.security.RequirePermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "客户信息与业务订单管理")
@RestController
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;

    @Operation(summary = "多条件分页查询正式客户档案（自动管户隔离与手机号脱敏）")
    @RequirePermission("customer:info:manage")
    @GetMapping
    public Result<PageResult<CustomerVO>> pageCustomers(CustomerQueryRequest request) {
        return Result.ok(customerService.pageCustomers(request));
    }

    @Operation(summary = "查询客户详情（校验数据权限，授权返回明文手机号与未活跃天数）")
    @RequirePermission("customer:info:manage")
    @GetMapping("/{id}")
    public Result<CustomerVO> getCustomerDetail(@PathVariable Long id) {
        return Result.ok(customerService.getCustomerDetail(id));
    }

    @Operation(summary = "新增正式客户档案（自动生成 BKyyyyMMddxxxx 唯一编号）")
    @RequirePermission("customer:info:manage")
    @PostMapping
    public Result<CustomerVO> createCustomer(@Valid @RequestBody CustomerSaveRequest request) {
        return Result.ok(customerService.createCustomer(request));
    }

    @Operation(summary = "修改正式客户档案")
    @RequirePermission("customer:info:manage")
    @PutMapping("/{id}")
    public Result<CustomerVO> updateCustomer(@PathVariable Long id,
                                             @Valid @RequestBody CustomerSaveRequest request) {
        return Result.ok(customerService.updateCustomer(id, request));
    }

    @Operation(summary = "逻辑删除客户档案")
    @RequirePermission("customer:info:transfer")
    @DeleteMapping("/{id}")
    public Result<Void> deleteCustomer(@PathVariable Long id) {
        customerService.deleteCustomer(id);
        return Result.ok();
    }

    @Operation(summary = "客户管户移交（同步更新未闭环流失记录负责人）")
    @RequirePermission("customer:info:transfer")
    @PostMapping("/{id}/transfer")
    public Result<CustomerVO> transferCustomer(@PathVariable Long id,
                                               @Valid @RequestBody CustomerTransferRequest request) {
        return Result.ok(customerService.transferCustomer(id, request));
    }

    @Operation(summary = "查询客户历史金融业务订单列表")
    @RequirePermission("customer:info:manage")
    @GetMapping("/{id}/orders")
    public Result<List<CustomerOrderVO>> listOrders(@PathVariable Long id) {
        return Result.ok(customerService.listOrders(id));
    }

    @Operation(summary = "录入客户金融业务订单（刷新上次交易时间、维护AUM并联动自动挽回流失预警）")
    @RequirePermission("customer:info:manage")
    @PostMapping("/{id}/orders")
    public Result<CustomerOrderVO> createOrder(@PathVariable Long id,
                                               @Valid @RequestBody CustomerOrderCreateRequest request) {
        return Result.ok(customerService.createOrder(id, request));
    }
}
