# 某银行客户关系管理系统（Bank CRM）

基于 **Spring Boot 3.4 (JDK 21) + MyBatis-Plus 3.5 + MySQL 8.0 + Vue 3 + Ant Design Vue 4 + ECharts 5** 的企业级银行客户关系管理系统，严格对标《综合实训指导书》题目（七）需求，并结合商业银行真实客户运营与内控实践构建完整闭环。

## 核心业务闭环与亮点特性

1. **营销管理（商机 → 专人指派 → 开发计划 → 自动转正）**
   - 营销机会全生命周期维护、多条件检索与状态统计，录入时支持**跨支行防撞单实时核验**。
   - 管理员/销售经理专人指派，采用 **MyBatis-Plus `@Version` 乐观锁（CAS）** 防止并发指派覆盖。
   - 客户开发计划支持时间轴/列表维护与执行效果跟踪；归档为**「开发成功」**时在单事务中自动生成唯一 `BKyyyyMMddxxxx` 编号并转正入库为正式客户。
2. **客户档案与历史业务订单**
   - 覆盖银行五大客群等级（普通客户、重点开发客户、大客户、合作伙伴、战略合作伙伴），支持零售/对公分类与 AUM 金融资产规模追踪。
   - 列表默认**金融手机号脱敏**（`138****5678`），详情页按权限授权查看明文；支持管户移交（同步流转未闭环流失记录负责人）。
   - 客户详情抽屉集成历史业务订单台账与快速录单，录单自动刷新「前次下单时间」、按产品类别智能联动 AUM，并对处于预警/暂缓态的客户**自动触发挽回闭环**。
3. **客户流失预警与两步挽留闭环**
   - 内置 `Spring Task` 每日凌晨自动扫描 + 前端**「立即检测流失预警」**一键演示按钮，幂等识别超 180 天未交易正常客户并量化在途风险敞口 AUM。
   - 支持**「暂缓流失」**（1:N 挽留措施时间轴 + 常用银行挽留策略快捷模板 + 挽留成功恢复正常）与**「确认流失」**（填报原因归档并同步冻结客户状态）。
4. **三级 RBAC 权限治理、管户数据隔离与审计日志**
   - 完整实现 **系统管理员 / 销售经理 / 客户经理** 三级角色菜单权限、按钮权限与 `ALL` / `SELF` 管户数据范围强制隔离。
   - 关键金融动作（指派、转正、移交、扫描预警、确认流失、角色权限变更）全量落库操作审计日志。
5. **私人银行级视觉控制台与 ECharts 经营驾驶舱**
   - 午夜海军蓝 + 香槟金 + 等宽金融数字（`tabular-nums`）设计体系；首页提供 KPI 卡片与五级客群、地区分布、营销漏斗、流失状态四大 ECharts 图表，按登录角色自动切换全行/个人管户口径。

## 仓库目录结构

```text
bank-crm/
├── docs/          # RESEARCH.md 行业调研、DESIGN.md 系统详细设计、PARALLEL_CONTRACTS.md 接口契约
├── sql/           # MySQL 8.0 建表脚本 (01_schema.sql) 与相对日期演示数据 (02_seed_data.sql)
├── backend/       # Spring Boot 3.4.5 + MyBatis-Plus 3.5.12 后端服务（含 17 项全链路集成测试）
└── frontend/      # Vue 3 + Vite + Ant Design Vue 4 + ECharts 5 前端控制台
```

## 快速启动指南

### 方式一：连接 MySQL 8.0（标准验收模式）
1. 在 MySQL 8.0 中依次执行 `sql/01_schema.sql` 与 `sql/02_seed_data.sql`。
2. 配置数据库环境变量（或修改 `backend/src/main/resources/application.yml`）：
   ```powershell
   $env:DB_HOST="127.0.0.1"; $env:DB_PORT="3306"; $env:DB_NAME="bank_crm"
   $env:DB_USERNAME="root"; $env:DB_PASSWORD="your_password"
   cd backend
   mvn spring-boot:run
   ```

### 方式二：内置 H2 MySQL 兼容模式（免配数据库一键演示）
```powershell
cd backend
mvn spring-boot:run "-Dspring-boot.run.profiles=h2"
```

### 启动前端控制台
```powershell
cd frontend
pnpm install
pnpm dev
```
* 前端地址：`http://localhost:5173`
* OpenAPI / Swagger 文档：`http://localhost:8080/swagger-ui.html`

### 运行全量自动化测试
```powershell
cd backend
mvn test
```

## 预置演示账号（统一密码 `123456`）

| 用户名 | 角色 | 姓名 / 所属网点 | 权限与数据范围说明 |
| :--- | :--- | :--- | :--- |
| `admin` | 系统管理员 | 张明（总行科技运营部） | 全部菜单 + 系统权限/审计治理 + 全行数据 |
| `sales_mgr` | 销售经理 | 李华（总行公司与零售营销部） | 全行业务数据 + 机会指派 / 客户移交 / 一键流失检测 |
| `rm_wang` | 客户经理 | 王芳（上海陆家嘴支行） | 管户隔离（仅本人 7 户客户及名下机会与预警） |
| `rm_chen` | 客户经理 | 陈浩（北京金融街支行） | 管户隔离（仅本人 5 户客户，可用于对比隔离验证） |
