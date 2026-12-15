# 并行开发模块共享接口与契约规范

> 供各独立 `git worktree` 子代理严格遵守，确保合并回 `main` 后零编译冲突、零字段错位。

## 1. 共享下拉接口契约（由 `feat/dashboard-system` 实现，营销与客户模块调用）
- `GET /api/v1/system/users/managers`（所有已登录用户均可访问，无需 `system:user` 权限）
- 返回：`Result<List<ManagerOptionVO>>`
  ```json
  [
    { "id": 3, "username": "rm_wang", "realName": "王芳", "branchName": "上海陆家嘴支行", "roleCode": "ACCOUNT_MANAGER", "roleName": "客户经理" }
  ]
  ```

## 2. 统一分页响应与请求参数
- 分页查询参数：`pageNum`（默认 1）、`pageSize`（默认 10）
- 响应：`Result<PageResult<T>>` → 前端经 `request.js` 解包后直接得到 `{ records, total, pageNum, pageSize }`

## 3. 统一前端 UI 规范
- 全部页面外层卡片统一使用 `.page-card` 类（CSS 变量见 `frontend/src/styles/theme.css`）
- 按钮与表单统一使用 Ant Design Vue 4 组件，权限按钮统一使用 `authStore.hasPerm('...')` 控制显示
- 日期统一格式 `YYYY-MM-DD HH:mm:ss` / `YYYY-MM-DD`
- 金额统一显示千分位与两位小数（如 `¥ 58,000,000.00` 或 `5,800.00 万元`）

## 4. 严格文件所有权边界（严禁越界修改）
- `feat/marketing`：仅限 `backend/.../module/marketing/{dto,service,controller}`、`backend/src/test/.../MarketingModuleTest.java`、`frontend/src/api/marketing.js`、`frontend/src/views/marketing/*`
- `feat/customer-churn`：仅限 `backend/.../module/customer/{dto,service,controller}`、`backend/.../module/churn/{dto,service,controller,job}`、`backend/src/test/.../CustomerChurnModuleTest.java`、`frontend/src/api/{customer,churn}.js`、`frontend/src/views/{customer,churn}/*`
- `feat/dashboard-system`：仅限 `backend/.../module/dashboard/*`、`backend/.../module/system/{dto,service,controller}`、`backend/src/test/.../DashboardSystemModuleTest.java`、`frontend/src/api/{dashboard,system}.js`、`frontend/src/views/DashboardView.vue`、`frontend/src/views/system/*`
- `feat/ui-design`：仅限 `frontend/src/styles/theme.css`、`frontend/src/App.vue`、`frontend/src/layout/MainLayout.vue`、`frontend/src/views/LoginView.vue`、`frontend/src/components/*`
