package com.bank.crm;

import com.bank.crm.common.BankCrmConstants;
import com.bank.crm.module.auth.dto.LoginRequest;
import com.bank.crm.module.auth.service.AuthService;
import com.bank.crm.module.churn.entity.CrmCustomerChurn;
import com.bank.crm.module.churn.mapper.CrmCustomerChurnMapper;
import com.bank.crm.module.customer.entity.CrmCustomer;
import com.bank.crm.module.customer.mapper.CrmCustomerMapper;
import com.bank.crm.module.system.entity.SysOperationLog;
import com.bank.crm.module.system.mapper.SysOperationLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
class CustomerChurnModuleTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthService authService;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CrmCustomerMapper customerMapper;

    @Autowired
    private CrmCustomerChurnMapper churnMapper;

    @Autowired
    private SysOperationLogMapper operationLogMapper;

    private String bearerToken(String username) {
        LoginRequest req = new LoginRequest();
        req.setUsername(username);
        req.setPassword("123456");
        return "Bearer " + authService.login(req).getToken();
    }

    @Test
    void dataScopeIsolationAndPhoneMaskingShouldEnforceStrictly() throws Exception {
        String wangToken = bearerToken("rm_wang");
        String adminToken = bearerToken("admin");

        // 1. 客户经理王芳（SELF 数据范围）分页查询：仅能看到本人管户的 7 户，且列表手机号全部脱敏、不暴露明文 phone
        mockMvc.perform(get("/api/v1/customers")
                        .param("pageNum", "1")
                        .param("pageSize", "20")
                        .param("managerId", "4") // 即使恶意传参陈浩 ID=4，后端也强制锁定本人 ID=3
                        .header("Authorization", wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(7))
                .andExpect(jsonPath("$.data.records", hasSize(7)))
                .andExpect(jsonPath("$.data.records[*].managerId", everyItem(is(3))))
                .andExpect(jsonPath("$.data.records[0].maskedPhone", containsString("****")))
                .andExpect(jsonPath("$.data.records[0].phone").value(nullValue()));

        // 2. 管理员查询全行客户应有 12 户
        mockMvc.perform(get("/api/v1/customers")
                        .param("pageNum", "1")
                        .param("pageSize", "20")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(12));

        // 3. 王芳查询本人名下客户详情（id=1 东海航运）：成功返回完整明文手机号与未活跃天数
        mockMvc.perform(get("/api/v1/customers/1")
                        .header("Authorization", wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customerNo").value("BK202611010001"))
                .andExpect(jsonPath("$.data.maskedPhone").value("139****7788"))
                .andExpect(jsonPath("$.data.phone").value("13901667788"))
                .andExpect(jsonPath("$.data.inactiveDays").isNumber());

        // 4. 王芳越权查询陈浩名下客户详情（id=2 博雅文化传媒）及订单：必须返回 403
        mockMvc.perform(get("/api/v1/customers/2")
                        .header("Authorization", wangToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        mockMvc.perform(get("/api/v1/customers/2/orders")
                        .header("Authorization", wangToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        // 5. 流失列表同样严格管户隔离：王芳只能看到自己名下的 2 条流失记录（id=1,2），看不到陈浩的 id=3
        mockMvc.perform(get("/api/v1/churns")
                        .header("Authorization", wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.records[*].managerId", everyItem(is(3))));
    }

    @Test
    void customerCreateUpdateAndDeleteLifecycleShouldWork() throws Exception {
        String wangToken = bearerToken("rm_wang");
        String salesToken = bearerToken("sales_mgr");

        // 客户经理新增客户：即使请求传入 managerId=4，也强制归属本人 id=3，且自动生成 BKyyyyMMddxxxx 编号
        String createJson = """
                {
                  "customerName": "上海瀚海半导体有限公司",
                  "customerType": "CORPORATE",
                  "region": "华东-上海",
                  "managerId": 4,
                  "customerLevel": "重点开发客户",
                  "contactName": "周立新",
                  "phone": "13817992233",
                  "aumBalance": 3500000.00,
                  "satisfaction": 5,
                  "creditRating": 5,
                  "remark": "科创园区拟开立基本结算户"
                }
                """;
        MvcResult createRes = mockMvc.perform(post("/api/v1/customers")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customerNo", startsWith("BK")))
                .andExpect(jsonPath("$.data.managerId").value(3))
                .andExpect(jsonPath("$.data.managerName").value("王芳"))
                .andReturn();

        JsonNode createdNode = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data");
        long newCustomerId = createdNode.path("id").asLong();
        assertThat(createdNode.path("customerNo").asText()).hasSize(14);

        // 编辑客户档案
        String updateJson = """
                {
                  "customerName": "上海瀚海半导体科技有限公司",
                  "customerType": "CORPORATE",
                  "region": "华东-上海",
                  "customerLevel": "大客户",
                  "contactName": "周立新",
                  "phone": "13817992233",
                  "aumBalance": 6000000.00,
                  "satisfaction": 5,
                  "creditRating": 5
                }
                """;
        mockMvc.perform(put("/api/v1/customers/" + newCustomerId)
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customerName").value("上海瀚海半导体科技有限公司"))
                .andExpect(jsonPath("$.data.customerLevel").value("大客户"));

        // 客户经理无 customer:info:transfer 权限，删除客户返回 403
        mockMvc.perform(delete("/api/v1/customers/" + newCustomerId)
                        .header("Authorization", wangToken))
                .andExpect(status().isForbidden());

        // 销售经理逻辑删除成功，随后查询返回 404
        mockMvc.perform(delete("/api/v1/customers/" + newCustomerId)
                        .header("Authorization", salesToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/customers/" + newCustomerId)
                        .header("Authorization", salesToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void transferCustomerShouldSyncOpenChurnRecordsAndAuditLog() throws Exception {
        String wangToken = bearerToken("rm_wang");
        String salesToken = bearerToken("sales_mgr");

        // 1. 客户经理王芳无移交权限，返回 403
        mockMvc.perform(post("/api/v1/customers/8/transfer")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetManagerId\": 4}"))
                .andExpect(status().isForbidden());

        // 2. 销售经理将客户 id=8（宏达精密模具厂，拥有未闭环流失记录 id=1, status=1 暂缓流失）从王芳(3)移交给陈浩(4)
        mockMvc.perform(post("/api/v1/customers/8/transfer")
                        .header("Authorization", salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetManagerId\": 4, \"remark\": \"跨区集团统一管户调整\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.managerId").value(4))
                .andExpect(jsonPath("$.data.managerName").value("陈浩"));

        // 3. 验证数据库：客户表与未闭环流失记录的管户经理均已同步更新为陈浩(4)
        CrmCustomer updatedCustomer = customerMapper.selectById(8L);
        assertThat(updatedCustomer.getManagerId()).isEqualTo(4L);
        assertThat(updatedCustomer.getManagerName()).isEqualTo("陈浩");

        CrmCustomerChurn syncedChurn = churnMapper.selectById(1L);
        assertThat(syncedChurn.getManagerId()).isEqualTo(4L);
        assertThat(syncedChurn.getManagerName()).isEqualTo("陈浩");

        // 4. 验证审计日志已写入
        long transferLogCount = operationLogMapper.selectCount(new LambdaQueryWrapper<SysOperationLog>()
                .eq(SysOperationLog::getModule, "客户管理")
                .eq(SysOperationLog::getAction, "管户移交"));
        assertThat(transferLogCount).isGreaterThanOrEqualTo(1L);
    }

    @Test
    void manualChurnScanShouldBeRestrictedToAllScopeAndStrictlyIdempotent() throws Exception {
        String wangToken = bearerToken("rm_wang");
        String salesToken = bearerToken("sales_mgr");

        // 1. 客户经理（SELF）调用全行手动扫描返回 403
        mockMvc.perform(post("/api/v1/churns/scan")
                        .header("Authorization", wangToken))
                .andExpect(status().isForbidden());

        // 2. 销售经理首次手动扫描：应精准扫出种子数据中超 180 天未下单的 2 户正常客户（id=11 钱佳宁、id=12 京西智创软件有限公司）
        mockMvc.perform(post("/api/v1/churns/scan")
                        .header("Authorization", salesToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scannedCount").value(2))
                .andExpect(jsonPath("$.data.newCustomerNames", containsInAnyOrder("钱佳宁", "京西智创软件有限公司")));

        // 验证两户客户状态均已变更为 CUSTOMER_WARNING(2)
        assertThat(customerMapper.selectById(11L).getStatus()).isEqualTo(BankCrmConstants.CUSTOMER_WARNING);
        assertThat(customerMapper.selectById(12L).getStatus()).isEqualTo(BankCrmConstants.CUSTOMER_WARNING);

        // 3. 紧接着执行第二次扫描：严格幂等，必须返回 scannedCount = 0，不重复插入流失记录
        mockMvc.perform(post("/api/v1/churns/scan")
                        .header("Authorization", salesToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scannedCount").value(0))
                .andExpect(jsonPath("$.data.newCustomerNames", empty()));
    }

    @Test
    void reprieveAndConfirmLossStateTransitionsShouldSyncCustomerStatus() throws Exception {
        String wangToken = bearerToken("rm_wang");

        // 种子流失记录 id=2（周晓雯，customerId=9）初始状态为 0（预警中），管户经理为王芳(3)
        assertThat(churnMapper.selectById(2L).getStatus()).isEqualTo(BankCrmConstants.CHURN_WARNING);

        // 1. 新增首条暂缓挽留措施 -> 状态应从 0(预警中) 自动流转为 1(暂缓流失)
        String reprieveJson = """
                {
                  "measureContent": "电话回访推荐季末专享年化3.15%结构性存款，并附赠私行机场贵宾厅权益",
                  "resultFeedback": "客户表示下周资金回笼后考虑转入，需继续跟进"
                }
                """;
        mockMvc.perform(post("/api/v1/churns/2/reprieves")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reprieveJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.operatorName").value("王芳"));

        assertThat(churnMapper.selectById(2L).getStatus()).isEqualTo(BankCrmConstants.CHURN_REPRIEVING);

        // 查询时间轴与列表计数验证
        mockMvc.perform(get("/api/v1/churns/2/reprieves")
                        .header("Authorization", wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)));

        mockMvc.perform(get("/api/v1/churns")
                        .param("customerName", "周晓雯")
                        .header("Authorization", wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records[0].status").value(BankCrmConstants.CHURN_REPRIEVING))
                .andExpect(jsonPath("$.data.records[0].reprieveCount").value(1))
                .andExpect(jsonPath("$.data.records[0].inactiveDays").value(greaterThanOrEqualTo(180)));

        // 2. 确认流失：未填原因校验 400
        mockMvc.perform(post("/api/v1/churns/2/confirm-loss")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lossReason\": \"\"}"))
                .andExpect(status().isBadRequest());

        // 3. 填报原因确认流失 -> 流失记录置为 2(确认流失)、记录 confirmLossTime，正式客户同步置为 0(已流失)
        mockMvc.perform(post("/api/v1/churns/2/confirm-loss")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lossReason\": \"客户家庭购房全额提现，短期内无闲置理财资金\"}"))
                .andExpect(status().isOk());

        CrmCustomerChurn confirmedChurn = churnMapper.selectById(2L);
        assertThat(confirmedChurn.getStatus()).isEqualTo(BankCrmConstants.CHURN_CONFIRMED);
        assertThat(confirmedChurn.getConfirmLossTime()).isNotNull();
        assertThat(confirmedChurn.getLossReason()).contains("家庭购房");

        CrmCustomer lostCustomer = customerMapper.selectById(9L);
        assertThat(lostCustomer.getStatus()).isEqualTo(BankCrmConstants.CUSTOMER_LOST);

        // 4. 已确认流失后再尝试添加暂缓措施应被拦截（409 状态冲突）
        mockMvc.perform(post("/api/v1/churns/2/reprieves")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reprieveJson))
                .andExpect(status().isConflict());
    }

    @Test
    void creatingNewOrderOnWarningCustomerShouldSyncAumAndAutoRecoverChurn() throws Exception {
        String wangToken = bearerToken("rm_wang");

        // 种子客户 id=8（宏达精密模具厂）：初始 status=2(流失预警)，AUM=4,100,000.00，关联流失记录 id=1(status=1 暂缓流失)
        CrmCustomer beforeCustomer = customerMapper.selectById(8L);
        java.time.LocalDateTime originalLastOrderTime = beforeCustomer.getLastOrderTime();
        assertThat(beforeCustomer.getStatus()).isEqualTo(BankCrmConstants.CUSTOMER_WARNING);
        assertThat(beforeCustomer.getAumBalance()).isEqualByComparingTo(new BigDecimal("4100000.00"));
        assertThat(churnMapper.selectById(1L).getStatus()).isEqualTo(BankCrmConstants.CHURN_REPRIEVING);

        // 为该客户录入一笔 200 万定期存款新订单（存款类默认同步累加 AUM）
        String orderJson = """
                {
                  "productType": "定期存款",
                  "productName": "企业专属大额存单1年期（挽留专享）",
                  "amount": 2000000.00,
                  "remark": "行长特批利率挽留续存成功"
                }
                """;
        mockMvc.perform(post("/api/v1/customers/8/orders")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderNo", startsWith("ORD")))
                .andExpect(jsonPath("$.data.aumSynced").value(true))
                .andExpect(jsonPath("$.data.autoRecovered").value(true));

        // 验证：1) 客户状态自动恢复为 CUSTOMER_NORMAL(1)；2) AUM 自动累加至 6,100,000.00；3) lastOrderTime 已刷新为最新
        CrmCustomer afterCustomer = customerMapper.selectById(8L);
        assertThat(afterCustomer.getStatus()).isEqualTo(BankCrmConstants.CUSTOMER_NORMAL);
        assertThat(afterCustomer.getAumBalance()).isEqualByComparingTo(new BigDecimal("6100000.00"));
        assertThat(afterCustomer.getLastOrderTime()).isAfter(originalLastOrderTime);

        // 验证：未闭环流失记录 id=1 已自动标记为 CHURN_RECOVERED(3)
        CrmCustomerChurn afterChurn = churnMapper.selectById(1L);
        assertThat(afterChurn.getStatus()).isEqualTo(BankCrmConstants.CHURN_RECOVERED);

        // 验证：新单自动挽回审计日志已记录
        long recoverLogCount = operationLogMapper.selectCount(new LambdaQueryWrapper<SysOperationLog>()
                .eq(SysOperationLog::getModule, "客户流失")
                .eq(SysOperationLog::getAction, "新单自动挽回"));
        assertThat(recoverLogCount).isGreaterThanOrEqualTo(1L);
    }

    @Test
    void manualRecoverChurnEndpointShouldRestoreNormalCustomerStatus() throws Exception {
        String wangToken = bearerToken("rm_wang");

        // 流失记录 id=2（周晓雯，customerId=9）直接点击挽留成功恢复正常
        mockMvc.perform(post("/api/v1/churns/2/recover")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remark\": \"客户确认下月初续投百万稳健理财\"}"))
                .andExpect(status().isOk());

        assertThat(churnMapper.selectById(2L).getStatus()).isEqualTo(BankCrmConstants.CHURN_RECOVERED);
        assertThat(customerMapper.selectById(9L).getStatus()).isEqualTo(BankCrmConstants.CUSTOMER_NORMAL);
    }
}
