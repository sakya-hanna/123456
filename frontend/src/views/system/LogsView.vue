<template>
  <div class="system-logs-page">
    <div class="page-card">
      <div class="view-header">
        <div>
          <h2 class="view-title">全链路操作审计日志</h2>
          <p class="view-subtitle">
            满足商业银行信息科技内控合规要求，对商机指派、开发转正、客户移交、确认流失与权限调整全程不可篡改留痕
          </p>
        </div>
        <a-space>
          <span class="audit-stat-pill">
            <AuditOutlined /> 累计检索记录 <strong>{{ pagination.total }}</strong> 条
          </span>
          <a-button @click="fetchLogs">
            <template #icon><ReloadOutlined /></template>
            刷新日志
          </a-button>
        </a-space>
      </div>

      <!-- 模块与关键词筛选栏 -->
      <div class="filter-bar">
        <a-select
          v-model:value="filters.module"
          placeholder="全部业务模块"
          allow-clear
          style="width: 180px"
          @change="handleSearch"
        >
          <a-select-option v-for="mod in moduleOptions" :key="mod" :value="mod">
            {{ mod }}
          </a-select-option>
        </a-select>

        <a-input
          v-model:value="filters.keyword"
          placeholder="搜索操作人 / 操作动作 / 目标对象摘要"
          allow-clear
          style="width: 320px"
          @pressEnter="handleSearch"
        >
          <template #prefix><SearchOutlined style="color: #94a3b8" /></template>
        </a-input>

        <a-button type="primary" @click="handleSearch">检索日志</a-button>
        <a-button @click="handleReset">重置条件</a-button>

        <div class="quick-module-pills">
          <span class="pill-caption">快捷筛选：</span>
          <span
            v-for="quick in quickModules"
            :key="quick"
            class="quick-pill"
            :class="{ active: filters.module === quick }"
            @click="selectQuickModule(quick)"
          >
            {{ quick }}
          </span>
        </div>
      </div>

      <!-- 审计日志数据表 -->
      <a-table
        row-key="id"
        size="middle"
        :columns="columns"
        :data-source="logList"
        :loading="loading"
        :pagination="pagination"
        :scroll="{ x: 1120 }"
        @change="handleTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'id'">
            <span class="mono-id">#{{ record.id }}</span>
          </template>

          <template v-else-if="column.key === 'module'">
            <span class="module-badge" :class="moduleBadgeClass(record.module)">
              {{ record.module || '其他模块' }}
            </span>
          </template>

          <template v-else-if="column.key === 'action'">
            <a-tag :color="actionTagColor(record.action)" class="action-tag">
              {{ record.action }}
            </a-tag>
          </template>

          <template v-else-if="column.key === 'operatorName'">
            <div class="operator-cell">
              <span class="operator-dot"></span>
              <span class="operator-name">{{ record.operatorName || '系统任务' }}</span>
            </div>
          </template>

          <template v-else-if="column.key === 'targetDesc'">
            <span class="target-desc-text">{{ record.targetDesc || '—' }}</span>
          </template>

          <template v-else-if="column.key === 'ipAddress'">
            <code class="ip-chip">{{ record.ipAddress || '127.0.0.1' }}</code>
          </template>

          <template v-else-if="column.key === 'createdAt'">
            <span class="mono-time">{{ formatDateTime(record.createdAt) }}</span>
          </template>
        </template>
      </a-table>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue';
import dayjs from 'dayjs';
import {
  ReloadOutlined,
  SearchOutlined,
  AuditOutlined
} from '@ant-design/icons-vue';
import { systemApi } from '@/api/system';

const loading = ref(false);
const logList = ref([]);

const filters = reactive({
  module: undefined,
  keyword: ''
});

const moduleOptions = [
  '系统认证',
  '营销机会',
  '开发计划',
  '客户管理',
  '客户流失',
  '流失管理',
  '用户管理',
  '权限管理'
];

const quickModules = ['营销机会', '开发计划', '客户管理', '客户流失', '用户管理', '权限管理'];

const pagination = reactive({
  current: 1,
  pageSize: 10,
  total: 0,
  showSizeChanger: true,
  showTotal: (total) => `共 ${total} 条审计记录`
});

const columns = [
  { title: '流水号', key: 'id', width: 82 },
  { title: '业务模块', key: 'module', width: 115 },
  { title: '操作动作', key: 'action', width: 145 },
  { title: '操作员工', key: 'operatorName', width: 110 },
  { title: '审计对象与变更摘要', key: 'targetDesc', width: 370, ellipsis: true },
  { title: '终端 IP', key: 'ipAddress', width: 125 },
  { title: '记录时间', key: 'createdAt', width: 170 }
];

function formatDateTime(val) {
  if (!val) return '—';
  const d = dayjs(val);
  return d.isValid() ? d.format('YYYY-MM-DD HH:mm:ss') : String(val);
}

function actionTagColor(action) {
  if (!action) return 'default';
  if (action.includes('删除') || action.includes('注销') || action.includes('禁用') || action.includes('确认流失') || action.includes('失败')) {
    return 'error';
  }
  if (action.includes('新增') || action.includes('创建') || action.includes('转正') || action.includes('启用') || action.includes('挽回')) {
    return 'success';
  }
  if (action.includes('指派') || action.includes('移交') || action.includes('权限') || action.includes('重置') || action.includes('暂缓')) {
    return 'warning';
  }
  if (action.includes('登录') || action.includes('扫描') || action.includes('检测')) {
    return 'processing';
  }
  return 'blue';
}

function moduleBadgeClass(mod) {
  if (!mod) return 'mod-default';
  if (mod.includes('权限') || mod.includes('用户')) return 'mod-gold';
  if (mod.includes('流失')) return 'mod-amber';
  if (mod.includes('客户') || mod.includes('开发')) return 'mod-emerald';
  if (mod.includes('营销')) return 'mod-blue';
  return 'mod-default';
}

async function fetchLogs() {
  loading.value = true;
  try {
    const res = await systemApi.getLogs({
      pageNum: pagination.current,
      pageSize: pagination.pageSize,
      module: filters.module || undefined,
      keyword: filters.keyword || undefined
    });
    logList.value = res?.records || [];
    pagination.total = Number(res?.total || 0);
  } finally {
    loading.value = false;
  }
}

function handleSearch() {
  pagination.current = 1;
  fetchLogs();
}

function handleReset() {
  filters.module = undefined;
  filters.keyword = '';
  pagination.current = 1;
  fetchLogs();
}

function selectQuickModule(mod) {
  filters.module = filters.module === mod ? undefined : mod;
  handleSearch();
}

function handleTableChange(pag) {
  pagination.current = pag.current;
  pagination.pageSize = pag.pageSize;
  fetchLogs();
}

onMounted(() => {
  fetchLogs();
});
</script>

<style scoped>
.view-header {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  margin-bottom: 18px;
}

.view-title {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  color: #0b1f3a;
}

.view-subtitle {
  margin: 4px 0 0;
  font-size: 13px;
  color: #64748b;
}

.audit-stat-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 12px;
  border-radius: 999px;
  background: #f1f5fb;
  border: 1px solid #dce5f2;
  font-size: 12.5px;
  color: #334155;
}

.audit-stat-pill strong {
  color: #0b1f3a;
  font-variant-numeric: tabular-nums;
}

.filter-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  padding: 14px 16px;
  margin-bottom: 16px;
  background: #f8fafd;
  border: 1px solid #e7edf6;
  border-radius: 10px;
}

.quick-module-pills {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-left: auto;
}

.pill-caption {
  font-size: 12px;
  color: #94a3b8;
}

.quick-pill {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  color: #475569;
  background: #ffffff;
  border: 1px solid #dce4f0;
  cursor: pointer;
  transition: all 0.18s ease;
}

.quick-pill:hover {
  border-color: #1449a8;
  color: #1449a8;
}

.quick-pill.active {
  background: #0b1f3a;
  border-color: #0b1f3a;
  color: #f3d689;
  font-weight: 600;
}

.mono-id {
  font-family: Consolas, "SF Mono", monospace;
  font-variant-numeric: tabular-nums;
  font-size: 12.5px;
  color: #64748b;
}

.module-badge {
  display: inline-block;
  padding: 2px 9px;
  border-radius: 5px;
  font-size: 12px;
  font-weight: 600;
}

.module-badge.mod-gold {
  background: rgba(200, 155, 60, 0.15);
  color: #966912;
}

.module-badge.mod-amber {
  background: rgba(217, 119, 6, 0.13);
  color: #b45309;
}

.module-badge.mod-emerald {
  background: rgba(5, 150, 105, 0.11);
  color: #047857;
}

.module-badge.mod-blue {
  background: rgba(20, 73, 168, 0.1);
  color: #1449a8;
}

.module-badge.mod-default {
  background: #eef2f8;
  color: #334155;
}

.action-tag {
  font-weight: 600;
  margin-inline-end: 0;
}

.operator-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.operator-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #1449a8;
}

.operator-name {
  font-weight: 600;
  color: #1e293b;
}

.target-desc-text {
  color: #334155;
  font-size: 13px;
}

.ip-chip {
  padding: 2px 7px;
  border-radius: 4px;
  background: #f1f5f9;
  color: #475569;
  font-family: Consolas, "SF Mono", monospace;
  font-size: 12px;
}

.mono-time {
  font-family: Consolas, "SF Mono", monospace;
  font-variant-numeric: tabular-nums;
  font-size: 12.5px;
  color: #475569;
}

@media (max-width: 1100px) {
  .quick-module-pills {
    margin-left: 0;
    width: 100%;
    padding-top: 4px;
  }
}
</style>
