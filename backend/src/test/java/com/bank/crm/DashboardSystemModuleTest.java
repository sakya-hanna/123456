package com.bank.crm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DashboardSystemModuleTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String loginAndGetToken(String username, String password) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "username", username,
                "password", password
        ));
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return root.path("data").path("token").asText();
    }

    @Test
    @Order(1)
    void dashboardShouldIsolateDataScopeBetweenAdminAndAccountManager() throws Exception {
        String adminToken = loginAndGetToken("admin", "123456");
        String wangToken = loginAndGetToken("rm_wang", "123456");

        MvcResult adminRes = mockMvc.perform(get("/api/v1/dashboard/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.scopeMode").value("ALL"))
                .andReturn();
        JsonNode adminData = objectMapper.readTree(adminRes.getResponse().getContentAsString()).path("data");

        MvcResult wangRes = mockMvc.perform(get("/api/v1/dashboard/overview")
                        .header("Authorization", "Bearer " + wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.scopeMode").value("SELF"))
                .andReturn();
        JsonNode wangData = objectMapper.readTree(wangRes.getResponse().getContentAsString()).path("data");

        // ADMIN 聚合全行 12 户正式客户，rm_wang 仅聚合本人管户 7 户
        assertThat(adminData.path("totalCustomers").asLong()).isEqualTo(12L);
        assertThat(wangData.path("totalCustomers").asLong()).isEqualTo(7L);
        assertThat(adminData.path("activeCustomers").asLong()).isGreaterThan(wangData.path("activeCustomers").asLong());

        BigDecimal adminAum = new BigDecimal(adminData.path("totalAum").asText());
        BigDecimal wangAum = new BigDecimal(wangData.path("totalAum").asText());
        assertThat(adminAum).isEqualByComparingTo("219880000.00");
        assertThat(wangAum).isEqualByComparingTo("179500000.00");
        assertThat(adminAum).isGreaterThan(wangAum);

        // 营销机会、流失状态、五级客群与近期动态完整性校验
        assertThat(adminData.path("developingChances").asLong()).isEqualTo(4L);
        assertThat(wangData.path("developingChances").asLong()).isEqualTo(3L);
        assertThat(adminData.path("confirmedLossCount").asLong()).isEqualTo(1L);
        assertThat(wangData.path("confirmedLossCount").asLong()).isZero();
        assertThat(adminData.path("customerLevelStats").size()).isEqualTo(5);
        assertThat(adminData.path("chanceFunnelStats").size()).isEqualTo(5);
        assertThat(adminData.path("churnStatusStats").size()).isEqualTo(4);
        assertThat(wangData.path("topChurnWarnings").size()).isEqualTo(2);

        // rm_wang 的近期动态不得泄露陈浩(rm_chen)的操作记录
        for (JsonNode logItem : wangData.path("recentLogs")) {
            assertThat(logItem.path("operatorName").asText()).isNotEqualTo("陈浩");
        }
    }

    @Test
    @Order(2)
    void accountManagerCanReadManagerDropdownButCannotAccessSystemAdminUsers() throws Exception {
        String wangToken = loginAndGetToken("rm_wang", "123456");

        // 跨模块共享接口：普通客户经理可正常拉取启用员工下拉选项
        MvcResult mgrRes = mockMvc.perform(get("/api/v1/system/users/managers")
                        .header("Authorization", "Bearer " + wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode managers = objectMapper.readTree(mgrRes.getResponse().getContentAsString()).path("data");
        assertThat(managers.isArray()).isTrue();
        assertThat(managers.size()).isGreaterThanOrEqualTo(4);
        JsonNode first = managers.get(0);
        assertThat(first.has("id")).isTrue();
        assertThat(first.has("username")).isTrue();
        assertThat(first.has("realName")).isTrue();
        assertThat(first.has("branchName")).isTrue();
        assertThat(first.has("roleCode")).isTrue();
        assertThat(first.has("roleName")).isTrue();

        // 越权访问员工管理接口必须返回 403
        mockMvc.perform(get("/api/v1/system/users")
                        .header("Authorization", "Bearer " + wangToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @Order(3)
    void employeeLifecycleLoginWithNewPasswordAndSelfProtectionShouldWork() throws Exception {
        String adminToken = loginAndGetToken("admin", "123456");

        // 1. 新增员工账号
        String createPayload = objectMapper.writeValueAsString(Map.of(
                "username", "rm_zhao_test",
                "password", "Bank@2026Init",
                "realName", "赵子轩",
                "phone", "13916889900",
                "branchName", "深圳福田支行",
                "roleId", 3,
                "status", 1
        ));
        MvcResult createRes = mockMvc.perform(post("/api/v1/system/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.roleName").value("客户经理"))
                .andExpect(jsonPath("$.data.phoneMasked").value("139****9900"))
                .andReturn();
        Long newUserId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 2. 重复用户名校验 -> 409
        mockMvc.perform(post("/api/v1/system/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));

        // 3. 使用新建密码登录成功
        String zhaoToken = loginAndGetToken("rm_zhao_test", "Bank@2026Init");
        assertThat(zhaoToken).isNotBlank();

        // 4. 重置密码并用新密码重新登录
        mockMvc.perform(put("/api/v1/system/users/" + newUserId + "/reset-password")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("newPassword", "Reset@8899"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        String zhaoResetToken = loginAndGetToken("rm_zhao_test", "Reset@8899");
        assertThat(zhaoResetToken).isNotBlank();

        // 5. 防删与防禁用当前登录管理员本人 (id = 1)
        mockMvc.perform(delete("/api/v1/system/users/1")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        mockMvc.perform(put("/api/v1/system/users/1/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        // 6. 清理测试新建员工
        mockMvc.perform(delete("/api/v1/system/users/" + newUserId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @Order(4)
    void rolePermissionUpdateBuiltInProtectionAndAuditLogsShouldWork() throws Exception {
        String adminToken = loginAndGetToken("admin", "123456");

        // 1. 获取权限字典
        mockMvc.perform(get("/api/v1/system/roles/permission-dict")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(5));

        // 2. 校验非法 dataScope 被拦截
        mockMvc.perform(post("/api/v1/system/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "roleCode", "INVALID_SCOPE_ROLE",
                                "roleName", "非法范围角色",
                                "dataScope", "BRANCH",
                                "permissions", List.of("dashboard:view")
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        // 3. 新增自定义角色并更新其权限
        MvcResult addRoleRes = mockMvc.perform(post("/api/v1/system/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "roleCode", "PRIVATE_BANKER",
                                "roleName", "私行财富顾问",
                                "dataScope", "SELF",
                                "permissions", List.of("dashboard:view", "customer:info:manage"),
                                "remark", "私人银行专属财富顾问角色"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roleCode").value("PRIVATE_BANKER"))
                .andReturn();
        Long customRoleId = objectMapper.readTree(addRoleRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(put("/api/v1/system/roles/" + customRoleId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "roleCode", "PRIVATE_BANKER",
                                "roleName", "高级私行财富顾问",
                                "dataScope", "ALL",
                                "permissions", List.of("dashboard:view", "customer:info:manage", "churn:manage:view"),
                                "remark", "升级为全行协同视野"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dataScope").value("ALL"))
                .andExpect(jsonPath("$.data.permissions.length()").value(3));

        // 4. 保护：禁止删除内置 ADMIN 角色(id=1) 及仍绑定员工的 ACCOUNT_MANAGER 角色(id=3)
        mockMvc.perform(delete("/api/v1/system/roles/1")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        mockMvc.perform(delete("/api/v1/system/roles/3")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));

        // 5. 删除无绑定员工的自定义角色
        mockMvc.perform(delete("/api/v1/system/roles/" + customRoleId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 6. 验证审计日志已自动记录并支持按模块与关键词分页检索
        MvcResult logRes = mockMvc.perform(get("/api/v1/system/logs")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("module", "权限管理")
                        .param("keyword", "PRIVATE_BANKER")
                        .param("pageNum", "1")
                        .param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode logData = objectMapper.readTree(logRes.getResponse().getContentAsString()).path("data");
        assertThat(logData.path("total").asLong()).isGreaterThanOrEqualTo(3L);
    }
}
