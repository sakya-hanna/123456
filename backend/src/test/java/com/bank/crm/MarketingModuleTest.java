package com.bank.crm;

import com.bank.crm.common.BankCrmConstants;
import com.bank.crm.module.customer.entity.CrmCustomer;
import com.bank.crm.module.customer.mapper.CrmCustomerMapper;
import com.bank.crm.module.system.entity.SysOperationLog;
import com.bank.crm.module.system.mapper.SysOperationLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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

import java.time.LocalDate;
import java.util.ArrayList;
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
class MarketingModuleTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CrmCustomerMapper customerMapper;

    @Autowired
    private SysOperationLogMapper operationLogMapper;

    private String obtainBearerToken(String username) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "username", username,
                "password", "123456"
        ));
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return "Bearer " + root.path("data").path("token").asText();
    }

    @Test
    @Order(1)
    void dataIsolationAndPhoneMaskingBetweenRmWangAndRmChen() throws Exception {
        String wangToken = obtainBearerToken("rm_wang");
        String chenToken = obtainBearerToken("rm_chen");
        String mgrToken = obtainBearerToken("sales_mgr");

        // rm_wang (userId=3) 仅能看到 creator_id=3 或 assignee_id=3 的机会，且列表手机号已脱敏
        MvcResult wangListRes = mockMvc.perform(get("/api/v1/sale-chances")
                        .param("pageNum", "1")
                        .param("pageSize", "50")
                        .header("Authorization", wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode wangRecords = objectMapper.readTree(wangListRes.getResponse().getContentAsString())
                .path("data").path("records");
        assertThat(wangRecords.isArray()).isTrue();
        assertThat(wangRecords.size()).isEqualTo(5);

        List<Long> wangVisibleIds = new ArrayList<>();
        for (JsonNode item : wangRecords) {
            wangVisibleIds.add(item.path("id").asLong());
            long creatorId = item.path("creatorId").asLong();
            long assigneeId = item.path("assigneeId").asLong(-1L);
            assertThat(creatorId == 3L || assigneeId == 3L).isTrue();
            assertThat(item.path("maskedPhone").asText()).contains("****");
            assertThat(item.path("phone").asText()).contains("****");
        }
        assertThat(wangVisibleIds).containsExactlyInAnyOrder(1L, 2L, 5L, 7L, 10L);

        // rm_chen (userId=4) 仅能看到 creator_id=4 或 assignee_id=4 的机会，与王芳严格隔离
        MvcResult chenListRes = mockMvc.perform(get("/api/v1/sale-chances")
                        .param("pageNum", "1")
                        .param("pageSize", "50")
                        .header("Authorization", chenToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode chenRecords = objectMapper.readTree(chenListRes.getResponse().getContentAsString())
                .path("data").path("records");
        List<Long> chenVisibleIds = new ArrayList<>();
        for (JsonNode item : chenRecords) {
            chenVisibleIds.add(item.path("id").asLong());
        }
        assertThat(chenVisibleIds).containsExactlyInAnyOrder(3L, 6L, 8L, 9L);

        // rm_wang 越权访问 rm_chen 的营销机会详情与开发计划列表，均返回 403
        mockMvc.perform(get("/api/v1/sale-chances/3").header("Authorization", wangToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        mockMvc.perform(get("/api/v1/dev-plans").param("chanceId", "3").header("Authorization", wangToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        // rm_wang 查看本人负责的机会详情时可获取完整授权手机号
        mockMvc.perform(get("/api/v1/sale-chances/1").header("Authorization", wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.phone").value("13918204511"))
                .andExpect(jsonPath("$.data.maskedPhone").value("139****4511"));

        // 销售经理拥有 ALL 数据权限，可查看全行全部 10 条种子机会
        mockMvc.perform(get("/api/v1/sale-chances")
                        .param("pageSize", "50")
                        .header("Authorization", mgrToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(10));
    }

    @Test
    @Order(2)
    void rmWangWithoutAssignPermissionShouldReturn403() throws Exception {
        String wangToken = obtainBearerToken("rm_wang");
        String assignPayload = objectMapper.writeValueAsString(Map.of(
                "assigneeId", 3,
                "version", 0
        ));

        mockMvc.perform(post("/api/v1/sale-chances/4/assign")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignPayload))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @Order(3)
    void createQueryEditDeleteAndValidationConstraints() throws Exception {
        String wangToken = obtainBearerToken("rm_wang");
        String mgrToken = obtainBearerToken("sales_mgr");

        // 防撞单检测：已建档客户命中提醒
        mockMvc.perform(get("/api/v1/sale-chances/check-collision")
                        .param("customerName", "东海航运国际物流集团")
                        .header("Authorization", wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasCollision").value(true));

        // 新增未指派营销机会
        String createBody = objectMapper.writeValueAsString(Map.of(
                "customerName", "浦江智芯微电子有限公司",
                "chanceSource", "企业宣讲",
                "contactName", "陆景行",
                "phone", "13817665544",
                "summary", "2500万科创研发授信意向",
                "customerLevel", "重点开发客户",
                "region", "华东-上海",
                "successRate", 65,
                "description", "张江园区集成电路设计企业融资接洽"
        ));
        MvcResult createRes = mockMvc.perform(post("/api/v1/sale-chances")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignStatus").value(BankCrmConstants.ASSIGN_UNASSIGNED))
                .andExpect(jsonPath("$.data.devStatus").value(BankCrmConstants.DEV_NOT_STARTED))
                .andReturn();
        long createdId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 编辑本人未归档机会成功
        String editBody = objectMapper.writeValueAsString(Map.of(
                "customerName", "浦江智芯微电子有限公司",
                "chanceSource", "企业宣讲",
                "contactName", "陆景行",
                "phone", "13817665544",
                "summary", "3000万科创研发授信与结算户开立",
                "customerLevel", "大客户",
                "region", "华东-上海",
                "successRate", 75,
                "description", "上调授信意向额度"
        ));
        mockMvc.perform(put("/api/v1/sale-chances/" + createdId)
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customerLevel").value("大客户"))
                .andExpect(jsonPath("$.data.highValue").value(true));

        // 已归档机会（#7 开发成功）禁止编辑 -> 409
        mockMvc.perform(put("/api/v1/sale-chances/7")
                        .header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));

        // 已指派机会（#1）禁止删除 -> 409
        mockMvc.perform(delete("/api/v1/sale-chances/1")
                        .header("Authorization", mgrToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));

        // 未指派机会允许创建人删除 -> 200，再次查询返回 404
        mockMvc.perform(delete("/api/v1/sale-chances/" + createdId)
                        .header("Authorization", wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        mockMvc.perform(get("/api/v1/sale-chances/" + createdId)
                        .header("Authorization", wangToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(4)
    void casOptimisticLockConcurrentAssignShouldRejectStaleVersionWith409() throws Exception {
        String mgrToken = obtainBearerToken("sales_mgr");
        String adminToken = obtainBearerToken("admin");

        String createBody = objectMapper.writeValueAsString(Map.of(
                "customerName", "长三角新能源储能集团",
                "chanceSource", "网点到访",
                "contactName", "韩振国",
                "phone", "13916008899",
                "summary", "4000万储能电站项目银团授信",
                "customerLevel", "战略合作伙伴",
                "region", "华东-上海",
                "successRate", 70
        ));
        MvcResult createdRes = mockMvc.perform(post("/api/v1/sale-chances")
                        .header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode createdData = objectMapper.readTree(createdRes.getResponse().getContentAsString()).path("data");
        long chanceId = createdData.path("id").asLong();
        int initialVersion = createdData.path("version").asInt();
        assertThat(initialVersion).isZero();

        // 销售经理携带 version=0 首次指派给王芳(id=3) -> 成功，version 自增为 1
        mockMvc.perform(post("/api/v1/sale-chances/" + chanceId + "/assign")
                        .header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assigneeId", 3,
                                "version", initialVersion
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignStatus").value(BankCrmConstants.ASSIGN_ASSIGNED))
                .andExpect(jsonPath("$.data.devStatus").value(BankCrmConstants.DEV_DEVELOPING))
                .andExpect(jsonPath("$.data.assigneeId").value(3))
                .andExpect(jsonPath("$.data.version").value(1));

        // 管理员同时仍携带旧版本号 version=0 尝试指派给陈浩(id=4) -> CAS 乐观锁拦截返回 409 Conflict
        mockMvc.perform(post("/api/v1/sale-chances/" + chanceId + "/assign")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assigneeId", 4,
                                "version", initialVersion
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    @Order(5)
    void devPlanCrudAndArchiveSuccessShouldAutoConvertCustomerAtomically() throws Exception {
        String mgrToken = obtainBearerToken("sales_mgr");
        String wangToken = obtainBearerToken("rm_wang");

        // 1. 销售经理创建并指派商机给王芳(id=3)
        MvcResult createdRes = mockMvc.perform(post("/api/v1/sale-chances")
                        .header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "customerName", "沪江半导体装备股份有限公司",
                                "chanceSource", "企业宣讲",
                                "contactName", "顾明远",
                                "phone", "13701996688",
                                "summary", "6000万晶圆设备进口信用证与基本户结算",
                                "customerLevel", "战略合作伙伴",
                                "region", "华东-上海",
                                "successRate", 80
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        long chanceId = objectMapper.readTree(createdRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/sale-chances/" + chanceId + "/assign")
                        .header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assigneeId", 3,
                                "version", 0
                        ))))
                .andExpect(status().isOk());

        // 2. 王芳在开发计划跟进台查询已指派给自己的商机
        mockMvc.perform(get("/api/v1/dev-plans/chances")
                        .param("customerName", "沪江半导体")
                        .header("Authorization", wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));

        // 3. 新增两条开发计划项，随后修改第一条执行效果、删除第二条
        MvcResult step1Res = mockMvc.perform(post("/api/v1/dev-plans")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "chanceId", chanceId,
                                "planDate", LocalDate.now().minusDays(3).toString(),
                                "planItem", "携国际业务部产品经理拜访CFO，定制进口开证费率减免方案"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        long step1Id = objectMapper.readTree(step1Res.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        MvcResult step2Res = mockMvc.perform(post("/api/v1/dev-plans")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "chanceId", chanceId,
                                "planDate", LocalDate.now().toString(),
                                "planItem", "临时备选跟进项"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        long step2Id = objectMapper.readTree(step2Res.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(put("/api/v1/dev-plans/" + step1Id)
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "planDate", LocalDate.now().minusDays(3).toString(),
                                "planItem", "携国际业务部产品经理拜访CFO，定制进口开证费率减免方案",
                                "execEffect", "企业董事会全票通过本行授信与结算方案，已完成面签"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.execEffect").value("企业董事会全票通过本行授信与结算方案，已完成面签"));

        mockMvc.perform(delete("/api/v1/dev-plans/" + step2Id)
                        .header("Authorization", wangToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/dev-plans")
                        .param("chanceId", String.valueOf(chanceId))
                        .header("Authorization", wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        // 4. 归档「开发成功」 -> 事务自动生成唯一 BKyyyyMMddxxxx 正式客户档案并回填 convertedCustomerId
        MvcResult archiveRes = mockMvc.perform(post("/api/v1/sale-chances/" + chanceId + "/archive")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "archiveResult", "DEV_SUCCESS",
                                "archiveRemark", "综合授信与外汇结算协议正式生效，转入正式战略客户管户"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.devStatus").value(BankCrmConstants.DEV_SUCCESS))
                .andExpect(jsonPath("$.data.successRate").value(100))
                .andReturn();

        JsonNode archivedData = objectMapper.readTree(archiveRes.getResponse().getContentAsString()).path("data");
        long convertedCustomerId = archivedData.path("convertedCustomerId").asLong();
        String convertedCustomerNo = archivedData.path("convertedCustomerNo").asText();

        assertThat(convertedCustomerId).isPositive();
        assertThat(convertedCustomerNo).matches("^BK\\d{12}$");

        CrmCustomer savedCustomer = customerMapper.selectById(convertedCustomerId);
        assertThat(savedCustomer).isNotNull();
        assertThat(savedCustomer.getCustomerNo()).isEqualTo(convertedCustomerNo);
        assertThat(savedCustomer.getCustomerName()).isEqualTo("沪江半导体装备股份有限公司");
        assertThat(savedCustomer.getCustomerType()).isEqualTo("CORPORATE");
        assertThat(savedCustomer.getManagerId()).isEqualTo(3L);
        assertThat(savedCustomer.getManagerName()).isEqualTo("王芳");
        assertThat(savedCustomer.getSourceChanceId()).isEqualTo(chanceId);
        assertThat(savedCustomer.getStatus()).isEqualTo(BankCrmConstants.CUSTOMER_NORMAL);
        assertThat(savedCustomer.getLastOrderTime()).isNotNull();

        // 5. 防重复转正：再次调用归档返回 409 Conflict，且已归档机会不可再增改开发计划
        mockMvc.perform(post("/api/v1/sale-chances/" + chanceId + "/archive")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "archiveResult", "DEV_SUCCESS",
                                "archiveRemark", "尝试重复提交"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));

        mockMvc.perform(post("/api/v1/dev-plans")
                        .header("Authorization", wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "chanceId", chanceId,
                                "planDate", LocalDate.now().toString(),
                                "planItem", "归档后禁止追加计划"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));

        // 6. 校验操作审计日志已记录开发成功转正与编号
        Long logCount = operationLogMapper.selectCount(
                new LambdaQueryWrapper<SysOperationLog>()
                        .eq(SysOperationLog::getModule, "开发计划")
                        .eq(SysOperationLog::getAction, "开发成功转正")
                        .like(SysOperationLog::getTargetDesc, convertedCustomerNo)
        );
        assertThat(logCount).isEqualTo(1L);
    }
}
