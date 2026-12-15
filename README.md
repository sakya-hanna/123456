# 某银行客户关系管理系统（Bank CRM）

基于 **Spring Boot 3.4 (JDK 21) + MyBatis-Plus + MySQL 8.0 + Vue 3 + Ant Design Vue 4 + ECharts 5** 的银行客户关系管理系统，覆盖营销机会管理、客户开发计划、客户信息与历史业务订单、客户流失预警与挽留、三级 RBAC 角色权限与数据隔离以及经营数据看板。

## 项目结构

- `docs/`：行业调研报告 (`RESEARCH.md`) 与系统详细设计文档 (`DESIGN.md`)
- `sql/`：MySQL 8.0 建表脚本 (`01_schema.sql`) 与银行演示数据 (`02_seed_data.sql`)
- `backend/`：Spring Boot 3 后端服务（默认对接 MySQL 8.0，支持 `--spring.profiles.active=h2` 零配置演示模式）
- `frontend/`：Vue 3 + Ant Design Vue 4 前端控制台

## 快速启动

### 1. 数据库初始化（MySQL 8.0）
依次执行 `sql/01_schema.sql` 与 `sql/02_seed_data.sql`，并通过环境变量或 `backend/src/main/resources/application.yml` 配置数据库连接。

> 如需免 MySQL 快速本地预览，可直接启用内置 `h2` Profile（自动初始化 9 张兼容表与全套演示数据）：
> ```powershell
> cd backend
> mvn spring-boot:run -Dspring-boot.run.profiles=h2
> ```

### 2. 启动前端
```powershell
cd frontend
pnpm install
pnpm dev
```
访问 `http://localhost:5173`，接口文档访问 `http://localhost:8080/swagger-ui.html`。

## 演示账号（统一密码 `123456`）

| 用户名 | 角色 | 姓名 / 网点 | 数据权限 |
| :--- | :--- | :--- | :--- |
| `admin` | 系统管理员 | 张明（总行科技运营部） | 全行数据 + 系统权限配置 |
| `sales_mgr` | 销售经理 | 李华（总行公司与零售营销部） | 全行数据 + 机会指派/客户移交/预警扫描 |
| `rm_wang` | 客户经理 | 王芳（上海陆家嘴支行） | 管户隔离（仅本人客户与机会） |
| `rm_chen` | 客户经理 | 陈浩（北京金融街支行） | 管户隔离（仅本人客户与机会） |
