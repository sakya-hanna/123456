# 某银行客户关系管理系统（Bank CRM）系统设计文档

> **文档定位**：本设计文档严格对标《综合实训指导书（2026-12-14）》题目（七）P59–63 要求，吸收商业银行 CRM 实战与 `gnza-admin` 数据权限/防撞单设计经验，既作为前后端编码的唯一契约（Single Source of Truth），也可直接作为《综合实训报告》“概述、需求分析、系统设计”章节的完整素材。

---

## 一、项目概述与软硬件环境

### 1.1 项目定位与设计原则
* **项目名称**：某银行客户关系管理系统（Bank CRM）
* **建设目标**：围绕银行客群（普通客户、重点开发客户、大客户、合作伙伴、战略合作伙伴），打通 **“营销机会 → 客户开发计划 → 正式客户档案 → 客户流失预警与挽留”** 全生命周期闭环，并通过 **管理员 / 销售经理 / 客户经理** 三级角色权限保障客户资源归属与数据安全。
* **工程原则**：
  1. **纯正银行域、零历史包袱**：全新独立仓库，不耦合多租户与外贸业务，命名、表结构与页面文案 100% 贴合银行业务。
  2. **闭环自动化、减少手工冗余**：开发计划标记「开发成功」自动转正建档；支持定时 + 一键扫描超期未交易客户进入流失预警池。
  3. **代码精简、答辩友好**：单体前后端分离架构，核心代码清晰可控，开箱附带银行演示种子数据与 ECharts 可视化看板。

### 1.2 软硬件开发环境（对齐本机实测环境）

| 类别 | 组件 / 规格 | 版本 / 说明 |
| :--- | :--- | :--- |
| **运行硬件环境** | 个人开发机 / 服务器 | CPU ≥ 4 核、内存 ≥ 8 GB、可用磁盘 ≥ 20 GB，支持主流现代浏览器（Chrome / Edge） |
| **后端技术栈** | JDK + Spring Boot + MyBatis-Plus | **JDK 21 LTS** (`21.0.10`) + **Spring Boot 3.4.x** + **MyBatis-Plus 3.5.x** + Maven `3.9.10` |
| **鉴权与安全** | JWT + BCrypt + 自定义权限拦截器 | 无状态 Bearer Token、密码加盐哈希（BCrypt）、敏感字段（手机号）脱敏 |
| **数据库** | MySQL Server | **MySQL 8.0**（字符集 `utf8mb4`，排序规则 `utf8mb4_unicode_ci`） |
| **前端技术栈** | Vue 3 + Vite + Ant Design Vue | **Node.js 22.x** + **pnpm** + **Vue 3.4+** + **Ant Design Vue 4.x** + Pinia + Vue Router 4 + Axios + **ECharts 5.x** |
| **接口文档** | SpringDoc OpenAPI (Knife4j / Swagger) | 自动生成在线接口调试文档，便于联调与答辩展示 |

### 1.3 推荐项目目录规划
为保持工作区整洁，项目将创建于独立子目录 `bank-crm/` 下：

```text
bank-crm/
├── sql/
│   ├── 01_schema.sql              # 完整建表 DDL（9张表 + 索引）
│   └── 02_seed_data.sql           # 角色、账号、银行业务演示数据
├── backend/                       # Spring Boot 3 单体后端
│   ├── pom.xml
│   └── src/main/java/com/bank/crm/
│       ├── common/                # 统一响应Result、错误码、全局异常处理、脱敏/分页工具
│       ├── config/                # WebMvc、CORS、MyBatis-Plus、OpenAPI、JWT拦截器
│       ├── security/              # AuthContext、@RequirePermission、数据权限工具
│       ├── module/
│       │   ├── auth/              # 登录、当前用户信息、修改密码
│       │   ├── dashboard/         # 首页KPI与ECharts多维聚合统计
│       │   ├── marketing/         # 营销机会管理 + 客户开发计划管理
│       │   ├── customer/          # 客户信息管理 + 客户业务订单记录
│       │   ├── churn/             # 客户流失管理 + 暂缓措施 + 定时预警扫描任务
│       │   └── system/            # 用户管理、角色权限管理、操作审计日志
│       └── BankCrmApplication.java
└── frontend/                      # Vue 3 + Ant Design Vue 4 前端
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── api/                   # 按模块封装的 Axios 接口
        ├── stores/                # user / permission Pinia 状态管理
        ├── router/                # 静态路由 + 基于角色的路由守卫
        ├── layout/                # 侧边栏导航 + 顶部用户信息栏
        ├── components/            # 公共图表卡片、状态标签、脱敏切换组件
        └── views/                 # 7大核心业务页面与抽屉/弹窗组件
```

---

## 二、业务需求分析与角色权限设计

### 2.1 系统角色用例图

```mermaid
flowchart LR
    Admin["系统管理员<br/>(ADMIN)"]
    SalesMgr["销售经理<br/>(SALES_MANAGER)"]
    AcctMgr["客户经理<br/>(ACCOUNT_MANAGER)"]

    UC_Auth["登录 / 退出 / 修改密码"]
    UC_Dash["经营数据看板 (ECharts)"]
    UC_ChanceCRUD["营销机会录入 / 编辑 / 删除"]
    UC_Assign["营销机会专人指派"]
    UC_Plan["制定客户开发计划 / 记录执行效果 / 归档"]
    UC_Cust["客户信息维护与多条件查询"]
    UC_Order["客户历史业务/订单查看与录入"]
    UC_ChurnScan["流失预警检测 / 查看流失池"]
    UC_Reprieve["暂缓流失 (挽留措施 / 恢复正常)"]
    UC_ConfirmLoss["确认流失 (填报流失原因)"]
    UC_Sys["用户管理 / 角色权限配置 / 审计日志"]

    Admin --> UC_Auth
    Admin --> UC_Dash
    Admin --> UC_ChanceCRUD
    Admin --> UC_Assign
    Admin --> UC_Plan
    Admin --> UC_Cust
    Admin --> UC_Order
    Admin --> UC_ChurnScan
    Admin --> UC_Reprieve
    Admin --> UC_ConfirmLoss
    Admin --> UC_Sys

    SalesMgr --> UC_Auth
    SalesMgr --> UC_Dash
    SalesMgr --> UC_ChanceCRUD
    SalesMgr --> UC_Assign
    SalesMgr --> UC_Plan
    SalesMgr --> UC_Cust
    SalesMgr --> UC_Order
    SalesMgr --> UC_ChurnScan
    SalesMgr --> UC_Reprieve
    SalesMgr --> UC_ConfirmLoss

    AcctMgr --> UC_Auth
    AcctMgr --> UC_Dash
    AcctMgr --> UC_ChanceCRUD
    AcctMgr --> UC_Plan
    AcctMgr --> UC_Cust
    AcctMgr --> UC_Order
    AcctMgr --> UC_ChurnScan
    AcctMgr --> UC_Reprieve
    AcctMgr --> UC_ConfirmLoss
```

### 2.2 三角色 RBAC 权限与数据隔离矩阵

系统同时落实 **功能权限（菜单/接口按钮级）** 与 **数据权限（管户隔离级）**，防止客户经理越权查看他人客户资源：

| 功能模块 / 操作 | 系统管理员 (`ADMIN`) | 销售经理 (`SALES_MANAGER`) | 客户经理 (`ACCOUNT_MANAGER`) | 权限标识编码 |
| :--- | :---: | :---: | :---: | :--- |
| **数据可见范围 (`data_scope`)** | **全部数据 (`ALL`)** | **全部业务数据 (`ALL`)** | **仅本人创建/管户 (`SELF`)** | — |
| **首页数据看板** | 全局统计 | 全局统计 | 个人管户统计 | `dashboard:view` |
| **营销机会 — 查看/新增/编辑** | 全部 | 全部 | 本人创建或被指派 | `marketing:chance:view/edit` |
| **营销机会 — 删除** | 允许（仅未指派） | 允许（仅未指派） | 仅删本人未指派 | `marketing:chance:delete` |
| **营销机会 — 专人指派/改派** | ✅ 允许 | ✅ 允许 | ❌ 禁止 | `marketing:chance:assign` |
| **客户开发计划 — 查看/维护/归档** | 全部 | 查看全部 | 仅维护指派给自己的机会 | `marketing:plan:manage` |
| **客户信息 — 查询/新增/编辑/订单** | 全部 | 全部 | 仅本人管户客户 | `customer:info:manage` |
| **客户信息 — 删除 / 客户移交** | ✅ 允许 | ✅ 移交管户经理 | ❌ 禁止 | `customer:info:transfer` |
| **客户流失 — 列表查看 / 一键检测** | 全部 + 手动扫描 | 全部 + 手动扫描 | 仅本人名下预警/流失客户 | `churn:manage:view` |
| **客户流失 — 暂缓流失 / 恢复正常** | ✅ 允许 | ✅ 允许 | ✅ 仅本人名下客户 | `churn:manage:reprieve` |
| **客户流失 — 确认流失** | ✅ 允许 | ✅ 允许 | ✅ 仅本人名下客户 | `churn:manage:confirm` |
| **查看完整明文手机号** | ✅ 允许 | ✅ 允许 | ✅ 仅本人名下客户 | `customer:phone:plain` |
| **用户管理 / 角色权限 / 操作日志** | ✅ 全部管理 | ❌ 不可见 | ❌ 不可见 | `system:user/role/log` |

### 2.3 核心业务状态机

#### (1) 营销机会与开发计划状态机
```mermaid
stateDiagram-v2
    [*] --> UNASSIGNED : 录入营销机会 (状态=0 未指派)
    UNASSIGNED --> DEVELOPING : 管理员/销售经理指派客户经理 (状态=1 开发中)
    DEVELOPING --> DEVELOPING : 改派负责人 / 持续新增开发计划项与执行效果
    DEVELOPING --> DEV_SUCCESS : 归档「开发成功」 (状态=2) 并自动转正建档
    DEVELOPING --> DEV_FAILED : 归档「开发失败」 (状态=3) 并记录归档备注
    DEV_SUCCESS --> [*]
    DEV_FAILED --> [*]
```

#### (2) 客户流失预警与挽留状态机
```mermaid
stateDiagram-v2
    [*] --> WARNING : 定时任务或一键检测发现超180天无交易 (状态=0 预警中)
    WARNING --> REPRIEVING : 点击「暂缓流失」录入首条挽留措施 (状态=1 暂缓流失)
    REPRIEVING --> REPRIEVING : 追加后续挽留措施与沟通反馈
    REPRIEVING --> RECOVERED : 挽留成功 / 客户产生新交易 (状态=3 已挽回)
    WARNING --> CONFIRMED : 直接点击「确认流失」填报原因 (状态=2 已确认流失)
    REPRIEVING --> CONFIRMED : 挽留失败，点击「确认流失」填报原因 (状态=2 已确认流失)
    RECOVERED --> [*] : 正式客户恢复 NORMAL
    CONFIRMED --> [*] : 正式客户标记 LOST
```

---

## 三、系统总体架构设计

### 3.1 技术分层架构图

```mermaid
flowchart TB
    subgraph Client["前端表现层 (Vue 3 + Ant Design Vue 4 + ECharts 5)"]
        UI["业务页面与抽屉交互<br/>Dashboard / 营销机会 / 开发计划 / 客户档案 / 流失管理 / 系统管理"]
        Router["Vue Router 动态鉴权守卫 + Pinia 状态存储"]
        Axios["Axios 请求拦截器 (自动携带 JWT / 统一错误提示)"]
        UI --> Router --> Axios
    end

    subgraph Server["后端应用层 (Spring Boot 3.4 + JDK 21)"]
        Filter["CORS 过滤器 & JWT 认证拦截器 (解析 UserContext)"]
        AOP["@RequirePermission 切面鉴权 & @OperationLog 审计切面"]
        Ctrl["REST Controller 层 (Bean Validation 参数校验 + OpenAPI)"]
        Svc["Service 业务层 (事务边界 / 状态机 / 数据权限过滤 / CAS指派)"]
        Job["Spring Task 定时任务 (每日扫描超期未下单客户生成流失预警)"]
        DAO["MyBatis-Plus Mapper 层 (LambdaQuery + 自定义统计 SQL)"]
        Filter --> AOP --> Ctrl --> Svc --> DAO
        Job --> Svc
    end

    subgraph Storage["数据持久层"]
        DB[("MySQL 8.0 数据库<br/>核心 6 表 + 3 闭环支撑表")]
    end

    Axios -->|"HTTP / JSON (RESTful API)"| Filter
    DAO --> DB
```

### 3.2 关键横切设计
* **统一接口响应契约**：
  ```json
  {
    "code": 200,
    "message": "ok",
    "data": { ... },
    "timestamp": 1797319200000
  }
  ```
  分页接口统一返回 `{ "records": [...], "total": 42, "pageNum": 1, "pageSize": 10 }`。
* **统一错误码分段**：`200` 成功、`400` 参数校验失败、`401` 未登录/Token过期、`403` 无权限、`409` 状态冲突/并发指派冲突、`500` 系统内部异常。
* **密码与令牌安全**：
  * 用户密码采用 `BCryptPasswordEncoder`（强度 10）加密存储，绝不明文落库。
  * JWT（HMAC-SHA256）包含 `userId`、`username`、`roleCode`、`dataScope`，默认有效期 12 小时。

---

## 四、数据库详细设计

### 4.1 概念 E-R 关系图

```mermaid
erDiagram
    sys_role ||--o{ sys_user : "1对多分配角色"
    sys_user ||--o{ crm_sale_chance : "创建或被指派"
    crm_sale_chance ||--o{ crm_dev_plan : "1对多制定计划"
    crm_sale_chance |o--o| crm_customer : "开发成功转正"
    sys_user ||--o{ crm_customer : "客户经理管户"
    crm_customer ||--o{ crm_customer_order : "1对多历史业务下单"
    crm_customer ||--o{ crm_customer_churn : "触发流失记录"
    crm_customer_churn ||--o{ crm_churn_reprieve : "1对多暂缓挽留措施"
    sys_user ||--o{ sys_operation_log : "产生操作审计日志"

    sys_role {
        bigint id PK
        varchar role_code UK
        varchar role_name
        varchar data_scope
        text permissions
    }
    sys_user {
        bigint id PK
        varchar username UK
        varchar password_hash
        varchar real_name
        bigint role_id FK
        varchar branch_name
        tinyint status
    }
    crm_sale_chance {
        bigint id PK
        varchar customer_name
        varchar chance_source
        varchar phone
        varchar summary
        varchar customer_level
        varchar region
        tinyint success_rate
        bigint assignee_id FK
        tinyint assign_status
        tinyint dev_status
        int version
    }
    crm_dev_plan {
        bigint id PK
        bigint chance_id FK
        varchar customer_name
        varchar contact_name
        varchar contact_phone
        date plan_date
        varchar plan_item
        varchar exec_effect
    }
    crm_customer {
        bigint id PK
        varchar customer_no UK
        varchar customer_name
        varchar region
        bigint manager_id FK
        varchar customer_level
        varchar phone
        decimal aum_balance
        datetime last_order_time
        tinyint status
    }
    crm_customer_order {
        bigint id PK
        bigint customer_id FK
        varchar order_no UK
        varchar product_type
        varchar product_name
        decimal amount
        datetime order_time
    }
    crm_customer_churn {
        bigint id PK
        bigint customer_id FK
        varchar customer_name
        bigint manager_id FK
        datetime last_order_time
        datetime confirm_loss_time
        tinyint status
        varchar loss_reason
    }
    crm_churn_reprieve {
        bigint id PK
        bigint churn_id FK
        varchar measure_content
        varchar result_feedback
        bigint operator_id FK
    }
    sys_operation_log {
        bigint id PK
        bigint operator_id FK
        varchar module
        varchar action
        varchar target_desc
    }
```

### 4.2 相对《指导书》原始表结构的规范化升级说明

> [!TIP]
> 本对照表可直接放入实训报告“数据库规范化设计”章节，说明我们为何满足 **1NF / 2NF / 3NF** 并消除原始参考表的数据冗余与缺陷。

| 指导书原始表名 | 本系统规范表名 | 保留的原始业务字段 | 本系统工程化升级点 |
| :--- | :--- | :--- | :--- |
| 图 7-1 营销机会信息表 (`Qdyh_*`) | `crm_sale_chance` | 客户名称、机会来源、联系电话、概要、负责人、成功几率、客户等级、所在地区、机会描述、机会指派 | 统一蛇形命名；负责人/指派人改为外键 `creator_id`/`assignee_id` + 冗余姓名快照；增加 `assign_status`、`dev_status`、`version`（乐观锁防并发指派） |
| 图 7-2 客户开发计划表 | `crm_dev_plan` | 客户名称、概要、联系人、联系电话、创建时间 | 补齐 `chance_id` 外键实现与营销机会的 1:N 关联；按 P60 文字需求补齐 `plan_date`、`plan_item`、`exec_effect` |
| 图 7-3 客户信息表 | `crm_customer` | 客户编号、客户名称、所在地区、客户经理、客户等级 | 客户编号唯一索引 `customer_no`；补充 `manager_id` 外键、`phone`、`aum_balance`（资产规模，体现银行特色）、`last_order_time`、`status`（正常/预警/已流失） |
| 图 7-4 客户流失管理信息表 | `crm_customer_churn` | 客户名称、客户经理、前次下单时间、确认流失日期 | 补齐 `customer_id` 外键、`status`（0预警/1暂缓/2已流失/3已挽回）、`loss_reason`（流失原因分析） |
| 图 7-5 用户信息表 | `sys_user` | 用户名、角色、密码 | 密码字段扩容至 `varchar(100)` 存 BCrypt 密文；角色改用外键 `role_id` 消除更新异常；增加 `real_name`、所属支行 `branch_name`、`status` |
| 图 7-6 角色信息表 | `sys_role` | 角色ID、角色名、指定权限 | 补齐原始表遗漏的字段类型，增加 `role_code`（唯一编码）、`data_scope`（`ALL`/`SELF` 数据权限）与 JSON 数组格式的 `permissions` |
| *(业务闭环新增)* | `crm_churn_reprieve` | 对应 P61“执行暂缓客户流失操作” | 拆分 1:N 暂缓措施明细表，满足 1NF，支持记录多轮挽留过程 |
| *(业务闭环新增)* | `crm_customer_order` | 对应 P60“查看以往的下单和流失情况” | 支撑客户历史银行业务记录（定期存款/理财/信贷/对公结算），自动维护 `last_order_time` |
| *(合规审计新增)* | `sys_operation_log` | 金融系统合规最佳实践 | 记录机会指派、确认流失、权限变更等关键操作，便于追溯 |

### 4.3 物理表结构详细设计

#### 1. 角色信息表 (`sys_role`)
| 字段名 | 类型 | 约束 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | — | 角色主键 ID |
| `role_code` | `VARCHAR(32)` | `NOT NULL, UNIQUE` | — | 角色编码：`ADMIN` / `SALES_MANAGER` / `ACCOUNT_MANAGER` |
| `role_name` | `VARCHAR(50)` | `NOT NULL` | — | 角色名称（系统管理员、销售经理、客户经理） |
| `data_scope` | `VARCHAR(16)` | `NOT NULL` | `'SELF'` | 数据范围：`ALL` 全部数据、`SELF` 仅本人管户 |
| `permissions` | `TEXT` | `NOT NULL` | — | 权限标识列表（JSON 数组字符串） |
| `remark` | `VARCHAR(200)` | `NULL` | `NULL` | 角色职责说明 |
| `created_at` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 创建时间 |
| `updated_at` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 更新时间 |

#### 2. 用户信息表 (`sys_user`)
| 字段名 | 类型 | 约束 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | — | 用户主键 ID |
| `username` | `VARCHAR(50)` | `NOT NULL, UNIQUE` | — | 登录用户名 |
| `password_hash` | `VARCHAR(100)` | `NOT NULL` | — | BCrypt 加密密码 |
| `real_name` | `VARCHAR(50)` | `NOT NULL` | — | 员工真实姓名 |
| `phone` | `VARCHAR(20)` | `NULL` | `NULL` | 员工联系电话 |
| `branch_name` | `VARCHAR(80)` | `NULL` | `'总行营业部'` | 所属网点/部门 |
| `role_id` | `BIGINT` | `NOT NULL, INDEX` | — | 关联 `sys_role.id` |
| `status` | `TINYINT` | `NOT NULL` | `1` | 状态：`1` 启用、`0` 禁用 |
| `deleted` | `TINYINT` | `NOT NULL` | `0` | 逻辑删除：`0` 未删、`1` 已删 |
| `created_at` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 创建时间 |
| `updated_at` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 更新时间 |

#### 3. 营销机会信息表 (`crm_sale_chance`)
| 字段名 | 类型 | 约束 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | — | 营销机会主键 ID |
| `customer_name` | `VARCHAR(80)` | `NOT NULL, INDEX` | — | 潜在客户名称 |
| `chance_source` | `VARCHAR(50)` | `NOT NULL` | — | 机会来源（网点到访/存量转介/线上申请/企业宣讲/外呼线索） |
| `contact_name` | `VARCHAR(50)` | `NULL` | `NULL` | 联系人姓名 |
| `phone` | `VARCHAR(20)` | `NOT NULL` | — | 联系电话 |
| `summary` | `VARCHAR(150)` | `NOT NULL` | — | 机会概要（如：500万大额存单意向） |
| `customer_level` | `VARCHAR(30)` | `NOT NULL` | `'重点开发客户'` | 拟定客户等级（普通客户/重点开发客户/大客户/合作伙伴/战略合作伙伴） |
| `region` | `VARCHAR(60)` | `NOT NULL` | — | 所在地区（如：华东-上海、华北-北京） |
| `success_rate` | `TINYINT` | `NOT NULL` | `50` | 预计成功几率（`0`–`100` 整数百分比） |
| `description` | `VARCHAR(500)` | `NULL` | `NULL` | 机会详细描述 |
| `creator_id` | `BIGINT` | `NOT NULL, INDEX` | — | 录入人/发起负责人 ID (`sys_user.id`) |
| `creator_name` | `VARCHAR(50)` | `NOT NULL` | — | 录入人姓名快照 |
| `assignee_id` | `BIGINT` | `NULL, INDEX` | `NULL` | 指派客户经理 ID (`sys_user.id`) |
| `assignee_name` | `VARCHAR(50)` | `NULL` | `NULL` | 指派客户经理姓名快照 |
| `assign_time` | `DATETIME` | `NULL` | `NULL` | 指派时间 |
| `assign_status` | `TINYINT` | `NOT NULL, INDEX` | `0` | 指派状态：`0` 未指派、`1` 已指派 |
| `dev_status` | `TINYINT` | `NOT NULL, INDEX` | `0` | 开发状态：`0` 未开发、`1` 开发中、`2` 开发成功、`3` 开发失败 |
| `archive_remark` | `VARCHAR(255)` | `NULL` | `NULL` | 归档结论/失败原因备注 |
| `converted_customer_id` | `BIGINT` | `NULL` | `NULL` | 开发成功后自动生成的正式客户 ID |
| `version` | `INT` | `NOT NULL` | `0` | 乐观锁版本号（防并发指派冲突） |
| `deleted` | `TINYINT` | `NOT NULL` | `0` | 逻辑删除标记 |
| `created_at` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 创建时间 |
| `updated_at` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 更新时间 |

#### 4. 客户开发计划表 (`crm_dev_plan`)
| 字段名 | 类型 | 约束 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | — | 计划项主键 ID |
| `chance_id` | `BIGINT` | `NOT NULL, INDEX` | — | 关联营销机会 ID (`crm_sale_chance.id`) |
| `customer_name` | `VARCHAR(80)` | `NOT NULL, INDEX` | — | 客户名称快照（支持按客户名称检索） |
| `summary` | `VARCHAR(150)` | `NULL` | `NULL` | 关联机会概要快照（支持按概要检索） |
| `contact_name` | `VARCHAR(50)` | `NULL` | `NULL` | 联系人姓名（支持按联系人检索） |
| `contact_phone` | `VARCHAR(20)` | `NULL` | `NULL` | 联系电话 |
| `plan_date` | `DATE` | `NOT NULL` | — | 计划执行日期 |
| `plan_item` | `VARCHAR(500)` | `NOT NULL` | — | 开发计划项具体内容（如：上门宣讲稳健理财方案） |
| `exec_effect` | `VARCHAR(500)` | `NULL` | `NULL` | 执行效果反馈（如：客户认可收益率，约下次签约） |
| `creator_id` | `BIGINT` | `NOT NULL` | — | 计划填写人 ID |
| `deleted` | `TINYINT` | `NOT NULL` | `0` | 逻辑删除标记 |
| `created_at` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 创建时间 |
| `updated_at` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 更新时间 |

#### 5. 客户信息表 (`crm_customer`)
| 字段名 | 类型 | 约束 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | — | 客户主键 ID |
| `customer_no` | `VARCHAR(32)` | `NOT NULL, UNIQUE` | — | 银行客户编号（规则：`BK` + 年月日 + 4位序号） |
| `customer_name` | `VARCHAR(80)` | `NOT NULL, INDEX` | — | 客户名称（个人或对公企业名） |
| `customer_type` | `VARCHAR(16)` | `NOT NULL` | `'RETAIL'` | 客户类型：`RETAIL` 零售客户、`CORPORATE` 对公客户 |
| `region` | `VARCHAR(60)` | `NOT NULL, INDEX` | — | 所在地区 |
| `manager_id` | `BIGINT` | `NOT NULL, INDEX` | — | 管户客户经理 ID (`sys_user.id`) |
| `manager_name` | `VARCHAR(50)` | `NOT NULL` | — | 客户经理姓名快照 |
| `customer_level` | `VARCHAR(30)` | `NOT NULL, INDEX` | `'普通客户'` | 客户等级：普通客户 / 重点开发客户 / 大客户 / 合作伙伴 / 战略合作伙伴 |
| `contact_name` | `VARCHAR(50)` | `NULL` | `NULL` | 主联系人 |
| `phone` | `VARCHAR(20)` | `NOT NULL` | — | 联系电话 |
| `aum_balance` | `DECIMAL(16,2)` | `NOT NULL` | `0.00` | 管理金融资产规模（AUM，单位：元） |
| `satisfaction` | `TINYINT` | `NOT NULL` | `4` | 客户满意度（1–5 星） |
| `credit_rating` | `TINYINT` | `NOT NULL` | `4` | 信用等级（1–5 星） |
| `last_order_time` | `DATETIME` | `NULL, INDEX` | `NULL` | 前次下单/业务交易时间（驱动流失预警） |
| `source_chance_id` | `BIGINT` | `NULL` | `NULL` | 来源营销机会 ID（若由商机转化） |
| `status` | `TINYINT` | `NOT NULL, INDEX` | `1` | 客户状态：`1` 正常、`2` 流失预警、`0` 已流失 |
| `remark` | `VARCHAR(500)` | `NULL` | `NULL` | 客户备注 |
| `deleted` | `TINYINT` | `NOT NULL` | `0` | 逻辑删除标记 |
| `created_at` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 建档时间 |
| `updated_at` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 更新时间 |

#### 6. 客户历史业务/订单表 (`crm_customer_order`)
| 字段名 | 类型 | 约束 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | — | 业务订单主键 ID |
| `order_no` | `VARCHAR(40)` | `NOT NULL, UNIQUE` | — | 业务单号（如：`ORD202612150001`） |
| `customer_id` | `BIGINT` | `NOT NULL, INDEX` | — | 关联 `crm_customer.id` |
| `product_type` | `VARCHAR(30)` | `NOT NULL` | — | 业务类别（定期存款/稳健理财/个人信贷/对公授信/基金保险） |
| `product_name` | `VARCHAR(100)` | `NOT NULL` | — | 具体金融产品名称 |
| `amount` | `DECIMAL(16,2)` | `NOT NULL` | `0.00` | 交易/认购金额（元） |
| `order_time` | `DATETIME` | `NOT NULL, INDEX` | — | 交易/下单时间 |
| `remark` | `VARCHAR(255)` | `NULL` | `NULL` | 备注 |
| `created_at` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 记录创建时间 |

#### 7. 客户流失管理信息表 (`crm_customer_churn`)
| 字段名 | 类型 | 约束 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | — | 流失记录主键 ID |
| `customer_id` | `BIGINT` | `NOT NULL, INDEX` | — | 关联 `crm_customer.id` |
| `customer_no` | `VARCHAR(32)` | `NOT NULL` | — | 客户编号快照 |
| `customer_name` | `VARCHAR(80)` | `NOT NULL, INDEX` | — | 客户名称快照 |
| `manager_id` | `BIGINT` | `NOT NULL, INDEX` | — | 管户客户经理 ID |
| `manager_name` | `VARCHAR(50)` | `NOT NULL` | — | 客户经理姓名快照 |
| `last_order_time` | `DATETIME` | `NULL` | `NULL` | 前次下单时间 |
| `warning_time` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 进入预警时间 |
| `confirm_loss_time` | `DATETIME` | `NULL` | `NULL` | 确认流失日期 |
| `status` | `TINYINT` | `NOT NULL, INDEX` | `0` | 状态：`0` 预警中、`1` 暂缓流失、`2` 确认流失、`3` 已挽回 |
| `loss_reason` | `VARCHAR(500)` | `NULL` | `NULL` | 确认流失原因（如：竞行存款利率更高、企业迁址、资金周转等） |
| `created_at` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 创建时间 |
| `updated_at` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 更新时间 |

#### 8. 暂缓流失措施明细表 (`crm_churn_reprieve`)
| 字段名 | 类型 | 约束 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | — | 措施主键 ID |
| `churn_id` | `BIGINT` | `NOT NULL, INDEX` | — | 关联 `crm_customer_churn.id` |
| `measure_content` | `VARCHAR(500)` | `NOT NULL` | — | 暂缓/挽留措施（如：电话回访并推荐年化 3.4% 专属大额存单） |
| `result_feedback` | `VARCHAR(500)` | `NULL` | `NULL` | 客户反馈与执行效果 |
| `operator_id` | `BIGINT` | `NOT NULL` | — | 操作人 ID |
| `operator_name` | `VARCHAR(50)` | `NOT NULL` | — | 操作人姓名 |
| `created_at` | `DATETIME` | `NOT NULL` | `CURRENT_TIMESTAMP` | 记录时间 |

#### 9. 操作审计日志表 (`sys_operation_log`)
| 字段名 | 类型 | 约束 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | — | 日志主键 ID |
| `operator_id` | `BIGINT` | `NULL` | `NULL` | 操作人 ID |
| `operator_name` | `VARCHAR(50)` | `NULL` | `NULL` | 操作人姓名 |
| `module` | `VARCHAR(40)` | `NOT NULL` | — | 业务模块（营销机会/开发计划/客户管理/流失管理/权限管理） |
| `action` | `VARCHAR(60)` | `NOT NULL` | — | 操作类型（指派负责人/开发成功转正/确认流失/修改角色权限等） |
| `target_desc` | `VARCHAR(255)` | `NULL` | `NULL` | 操作对象摘要 |
| `ip_address` | `VARCHAR(64)` | `NULL` | `NULL` | 请求来源 IP |
| `created_at` | `DATETIME` | `NOT NULL, INDEX` | `CURRENT_TIMESTAMP` | 操作时间 |

---

## 五、核心业务规则与关键算法设计

### 5.1 营销机会防并发指派机制（CAS 乐观锁）
借鉴生产级 CRM 防止“双主管同时指派导致覆盖”的实践：
* 仅允许对 `dev_status IN (0, 1)` 的未归档机会执行指派/改派，且目标人必须是有效且启用的员工。
* 更新时携带条件 `WHERE id = #{id} AND version = #{version}`，将 `assignee_id`、`assign_time = NOW()`、`assign_status = 1`、`dev_status = 1`、`version = version + 1` 原子写入；若影响行数为 `0`，返回 `409 Conflict` 提示“该营销机会已被他人更新，请刷新后重试”。

### 5.2 开发计划「开发成功」事务联动转正算法
当客户经理将某营销机会归档为 **开发成功 (`dev_status = 2`)** 时，在单个 `@Transactional` 事务中顺序执行：
1. 校验权限（数据范围归属）与状态前提（必须为 `dev_status == 1` 开发中，防重复转正）。
2. 自动生成唯一银行客户编号：`BK` + `yyyyMMdd` + 当日 4 位递增序列（或 4 位随机数加唯一约束兜底）。
3. 将营销机会中的客户名称、地区、客户等级、联系人、电话、指派经理自动写入 `crm_customer`（`status = 1`，`last_order_time = NOW()`，`source_chance_id = chance.id`）。
4. 更新 `crm_sale_chance`：`dev_status = 2`、`success_rate = 100`、`converted_customer_id = newCustomer.id`、`archive_remark = remark`。
5. 写入 `sys_operation_log` 留痕。

### 5.3 客户流失预警扫描算法与挽留闭环
* **触发方式（双通道）**：
  1. **定时自动扫描**：使用 `@Scheduled(cron = "0 0 2 * * ?")` 每日凌晨 2:00 自动执行。
  2. **手动一键检测**：前端「客户流失管理」页提供 **「立即检测流失预警」** 按钮（仅管理员/销售经理可用），答辩时可现场一键演示扫描新增预警客户！
* **预警判定规则**：
  筛选 `crm_customer` 中满足以下全部条件的客户：
  * `deleted = 0` 且 `status = 1`（当前为正常客户）；
  * `last_order_time IS NOT NULL AND last_order_time < DATE_SUB(NOW(), INTERVAL 180 DAY)`（超过 6 个月无新业务/下单；若建档超过 180 天且从未下单，亦纳入预警）；
  * 在 `crm_customer_churn` 中不存在未闭环记录（`status IN (0, 1)`），保证**幂等不重复生成**。
* **两步挽留联动**：
  * **暂缓流失**：往 `crm_churn_reprieve` 插入挽留措施，若当前流失记录状态为 `0`（预警中），自动流转为 `1`（暂缓流失）。
  * **挽留成功（恢复正常）**：将 `crm_customer_churn.status` 置为 `3`（已挽回），同步将 `crm_customer.status` 恢复为 `1`（正常）；此外，当客户在「客户订单」模块录入一笔新交易时，自动刷新 `crm_customer.last_order_time`，若该客户处于预警/暂缓态，提示或自动标记已挽回。
  * **确认流失**：必填 `loss_reason`，更新 `crm_customer_churn.status = 2`、`confirm_loss_time = NOW()`，同步将 `crm_customer.status` 置为 `0`（已流失）并记录审计日志。

### 5.4 数据权限动态过滤与敏感数据脱敏
* **数据权限拦截策略**：在 Service 查询入口统一从 `AuthContext` 读取当前用户的 `dataScope`：
  * `ALL`（管理员 / 销售经理）：不附加管户人限制，可按页面筛选条件查看全行或指定客户经理数据。
  * `SELF`（客户经理）：强制注入过滤条件（营销机会：`creator_id = currentUserId OR assignee_id = currentUserId`；开发计划：关联机会 `assignee_id = currentUserId`；正式客户/流失记录：`manager_id = currentUserId`），即使前端篡改参数也无法越权读取他人客户。
* **手机号脱敏**：列表接口默认返回脱敏手机号（如 `138****5678`），仅在查看详情或点击“显示完整号码”且通过权限校验时展示明文，提升金融合规质感。

---

## 六、RESTful API 接口设计清单

所有业务接口均以 `/api/v1` 为前缀，除 `/api/v1/auth/login` 外均需请求头 `Authorization: Bearer <token>`。

| 模块 | 方法与路径 | 说明 | 所需权限 |
| :--- | :--- | :--- | :--- |
| **认证** | `POST /api/v1/auth/login` | 用户名密码登录，返回 JWT、用户信息、角色与权限列表 | 公开 |
| | `GET /api/v1/auth/me` | 获取当前登录态与最新角色权限 | 已登录 |
| | `PUT /api/v1/auth/password` | 当前用户修改密码 | 已登录 |
| **看板** | `GET /api/v1/dashboard/overview` | 顶部 4 项 KPI + 客户等级饼图 + 地区分布 + 营销漏斗 + 流失状态统计 | `dashboard:view` |
| **营销机会** | `GET /api/v1/sale-chances` | 分页条件查询（客户名/来源/等级/地区/指派状态/开发状态） | `marketing:chance:view` |
| | `POST /api/v1/sale-chances` | 新增营销机会 | `marketing:chance:edit` |
| | `PUT /api/v1/sale-chances/{id}` | 修改营销机会 | `marketing:chance:edit` |
| | `DELETE /api/v1/sale-chances/{id}` | 删除未指派营销机会 | `marketing:chance:delete` |
| | `POST /api/v1/sale-chances/{id}/assign` | 指派/改派客户经理（含 `version` 乐观锁校验） | `marketing:chance:assign` |
| **开发计划** | `GET /api/v1/dev-plans/chances` | 查询已指派的机会列表（按客户名/概要/联系人/开发状态筛选） | `marketing:plan:manage` |
| | `GET /api/v1/dev-plans?chanceId={id}` | 获取某营销机会下的全部开发计划项列表 | `marketing:plan:manage` |
| | `POST /api/v1/dev-plans` | 新增开发计划项 | `marketing:plan:manage` |
| | `PUT /api/v1/dev-plans/{id}` | 修改计划项或填写执行效果 | `marketing:plan:manage` |
| | `DELETE /api/v1/dev-plans/{id}` | 删除计划项 | `marketing:plan:manage` |
| | `POST /api/v1/sale-chances/{id}/archive` | 归档开发结果（`DEV_SUCCESS` 自动转正建档 / `DEV_FAILED` 失败归档） | `marketing:plan:manage` |
| **客户管理** | `GET /api/v1/customers` | 分页组合查询（编号/名称/地区/客户经理/等级/状态） | `customer:info:manage` |
| | `GET /api/v1/customers/{id}` | 客户详情（含明文手机号授权字段） | `customer:info:manage` |
| | `POST /api/v1/customers` | 新增正式客户 | `customer:info:manage` |
| | `PUT /api/v1/customers/{id}` | 编辑客户档案 | `customer:info:manage` |
| | `DELETE /api/v1/customers/{id}` | 逻辑删除客户 | `customer:info:transfer` |
| | `POST /api/v1/customers/{id}/transfer` | 客户管户移交（变更 `manager_id`） | `customer:info:transfer` |
| | `GET /api/v1/customers/{id}/orders` | 查询客户历史业务/订单列表 | `customer:info:manage` |
| | `POST /api/v1/customers/{id}/orders` | 录入客户新业务单（自动刷新 `last_order_time`） | `customer:info:manage` |
| **流失管理** | `GET /api/v1/churns` | 分页查询流失预警与已流失记录（按客户名/经理/状态筛选） | `churn:manage:view` |
| | `POST /api/v1/churns/scan` | 手动触发一次流失预警扫描，返回本次新增预警数 | `churn:manage:view` |
| | `GET /api/v1/churns/{id}/reprieves` | 查询某流失记录下的全部暂缓措施时间轴 | `churn:manage:view` |
| | `POST /api/v1/churns/{id}/reprieves` | 执行「暂缓流失」：新增挽留措施并流转状态为暂缓中 | `churn:manage:reprieve` |
| | `POST /api/v1/churns/{id}/recover` | 挽留成功：解除预警并恢复正式客户正常状态 | `churn:manage:reprieve` |
| | `POST /api/v1/churns/{id}/confirm-loss` | 执行「确认流失」：填写流失原因、记录日期并同步客户为已流失 | `churn:manage:confirm` |
| **系统权限** | `GET /api/v1/system/users` | 分页查询员工账号；支持 `GET /api/v1/system/users/managers` 下拉选项 | `system:user` / 已登录(下拉) |
| | `POST/PUT/DELETE /api/v1/system/users` | 员工账号增删改及启停控制 | `system:user` |
| | `GET/POST/PUT/DELETE /api/v1/system/roles` | 角色列表与权限配置（含权限点字典接口） | `system:role` |
| | `GET /api/v1/system/logs` | 操作审计日志分页查询 | `system:log` |

---

## 七、前端页面与视觉交互设计

### 7.1 视觉语言定位
* **整体风格**：现代银行/金融企业级控制台美学——主色调采用稳重深海金融蓝 (`#165DFF` / `#0F2942`) 搭配浅灰画布 (`#F5F7FA`) 与纯白圆角卡片，点缀琥珀橙（流失预警）与翡翠绿（开发成功/正常客户）状态标签。
* **交互原则**：采用「筛选区 + 简洁数据表 + 右侧滑出详情抽屉（Drawer）」的现代化中后台范式，避免频繁路由跳转打断操作心流。

### 7.2 核心页面清单（7 个路由）

| 菜单层级 | 路由路径 | 页面名称与核心交互 |
| :--- | :--- | :--- |
| 登录页 | `/login` | 银行金融风居中卡片登录页，底部提供 **「演示账号一键填充」**（管理员 / 销售经理 / 客户经理），答辩切换角色 1 秒搞定 |
| 工作台 | `/dashboard` | 顶部 4 枚 KPI 指标卡（总客户数、AUM 总规模、跟进中营销机会、待处理流失预警）+ ECharts 4 图（客户等级构成环形图、营销机会转化漏斗图、客户地区分布柱状图、客户流失原因/状态统计图） |
| 营销管理 | `/marketing/chances` | 营销机会列表 + 多条件搜索 + 新增/编辑弹窗 + **指派客户经理弹窗**（仅管理员/销售经理可见操作按钮） |
| 营销管理 | `/marketing/plans` | 已指派机会跟进台：左侧/列表按客户名、概要、联系人筛选；点击「开发计划」右侧打开 **抽屉**，支持增改开发计划项、填写执行效果，以及顶部醒目的 **「开发成功（自动转正式客户）」/「开发失败」** 归档按钮 |
| 客户管理 | `/customer/list` | 客户档案表格（手机号默认脱敏 + 小眼睛切换）+ 多条件筛选（编号/名称/地区/经理/等级/状态）+ **客户详情抽屉**（Tab 1 基础档案与资产信息、Tab 2 历史银行业务订单列表与快速下单）+ 客户移交弹窗 |
| 客户管理 | `/customer/churn` | 流失预警与流失池列表 + 顶部 **「立即检测流失预警」** 按钮；操作列提供 **「暂缓流失」**（右侧抽屉展示挽留措施时间轴，可新增措施或点「挽留成功恢复正常」）与 **「确认流失」**（弹窗填报流失原因） |
| 系统管理 | `/system/users`、`/system/roles`、`/system/logs` | 仅管理员可见：员工账号与角色绑定管理、角色菜单权限与数据权限勾选矩阵、操作审计日志表 |

---

## 八、预置演示数据与分阶段实施计划

### 8.1 预置演示账号（密码统一为 `123456`，落库为 BCrypt 密文）
* **系统管理员**：`admin`（张明，总行科技运营部 — 拥有全部菜单与全局数据权限）
* **销售经理**：`sales_mgr`（李华，零售与对公营销部经理 — 拥有全局业务数据、指派机会、管户移交与流失检测权限，无系统权限配置菜单）
* **客户经理 A**：`rm_wang`（王芳，上海分行客户经理 — 仅看自己名下的机会、计划、客户与流失预警）
* **客户经理 B**：`rm_chen`（陈浩，北京分行客户经理 — 用于现场演示与 `rm_wang` 之间严格的数据权限隔离！）

### 8.2 预置银行场景种子数据
* **12+ 条正式客户**：覆盖 5 种客户等级（普通客户、重点开发客户、大客户、合作伙伴、战略合作伙伴），包含零售高净值客户与对公企业客户；其中刻意预置 **2 位超过 180 天未交易但尚未扫描的正常客户**，用于现场点击「立即检测流失预警」演示动态扫描效果！
* **10+ 条营销机会与配套开发计划**：覆盖「未指派」「开发中」「开发成功」「开发失败」四种状态。
* **3+ 条客户流失记录**：分别处于「预警中」「暂缓流失（带历史挽留措施）」「确认流失（带原因分析）」，打开页面即有丰富图表与列表展示。

### 8.3 分阶段实施与验证里程碑

| 阶段 | 主要交付内容 | 验收标准 |
| :--- | :--- | :--- |
| **Phase 1：数据库与后端脚手架** | 初始化 `bank-crm/sql/` DDL & 种子数据；搭建 Spring Boot 3 + MyBatis-Plus + JWT + 全局异常 + 权限注解框架 | MySQL 成功导入 9 张表与演示数据；后端启动无报错，Swagger 可访问，登录接口返回正确 JWT |
| **Phase 2：后端核心业务模块** | 实现营销机会（含 CAS 指派）、开发计划（含事务转正）、客户与订单、流失预警定时任务与暂缓/确认闭环、看板统计、系统管理 | 全模块 API 联调通过；数据权限隔离、转正联动、流失扫描幂等性均经接口测试验证 |
| **Phase 3：前端控制台与图表** | 初始化 Vue 3 + Vite + Ant Design Vue 4 项目；完成 7 大页面、角色动态菜单、ECharts 看板、脱敏与抽屉交互 | 三个角色分别登录切换验证权限与数据隔离；端到端跑通“录机会→指派→写计划→开发成功转正→录入订单→扫描流失→暂缓/确认流失”全流程 |
| **Phase 4：自测、打包与报告素材整理** | 边界校验与 UI 细节打磨；编写项目 `README.md` 启动说明；导出 E-R 图、运行截图与关键核心源码片段辅助编写《综合实训报告》 | 前后端零控制台报错、一键可复现启动，达到验收“优”标准 |
