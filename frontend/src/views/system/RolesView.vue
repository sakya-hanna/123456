<template>
  <div class="system-roles-page">
    <div class="page-card">
      <div class="view-header">
        <div>
          <h2 class="view-title">角色功能权限与管户数据范围配置</h2>
          <p class="view-subtitle">
            基于金融双层内控模型：同时管控「菜单/按钮级功能权限」与「全行 ALL / 管户 SELF 数据隔离边界」，权限保存后对在线员工下一笔请求即时生效
          </p>
        </div>
        <a-space>
          <a-button @click="loadData">
            <template #icon><ReloadOutlined /></template>
            刷新
          </a-button>
          <a-button
            v-if="authStore.hasPerm('system:role')"
            type="primary"
            @click="openCreateDrawer"
          >
            <template #icon><PlusOutlined /></template>
            新增自定义角色
          </a-button>
        </a-space>
      </div>

      <!-- 角色矩阵概览卡片组 -->
      <a-spin :spinning="loading">
        <a-row :gutter="[16, 16]" class="role-cards-grid">
          <a-col v-for="role in roles" :key="role.id" :xs="24" :md="12" :xl="8">
            <div class="role-card" :class="{ 'is-builtin': role.builtIn }">
              <div class="role-card-top">
                <div class="role-title-group">
                  <div class="role-icon" :class="role.dataScope === 'ALL' ? 'gold' : 'blue'">
                    <SafetyCertificateOutlined v-if="role.builtIn" />
                    <TeamOutlined v-else />
                  </div>
                  <div>
                    <div class="role-name-row">
                      <span class="role-name">{{ role.roleName }}</span>
                      <a-tag v-if="role.builtIn" color="gold" class="mini-tag">系统内置</a-tag>
                    </div>
                    <div class="role-code">{{ role.roleCode }}</div>
                  </div>
                </div>

                <span class="scope-badge" :class="role.dataScope === 'ALL' ? 'is-all' : 'is-self'">
                  {{ role.dataScope === 'ALL' ? '全行数据 (ALL)' : '管户隔离 (SELF)' }}
                </span>
              </div>

              <p class="role-remark">{{ role.remark || '暂无角色职责描述' }}</p>

              <div class="role-metrics">
                <div class="metric-box">
                  <span class="metric-label">在岗绑定员工</span>
                  <span class="metric-val">{{ role.userCount || 0 }} <small>人</small></span>
                </div>
                <div class="metric-divider"></div>
                <div class="metric-box">
                  <span class="metric-label">已授权权限点</span>
                  <span class="metric-val">{{ role.permissions?.length || 0 }} <small>/ {{ totalPermCount }} 项</small></span>
                </div>
              </div>

              <div class="role-card-actions">
                <a-button type="primary" ghost size="small" @click="openEditDrawer(role)">
                  <template #icon><SettingOutlined /></template>
                  配置权限与范围
                </a-button>

                <a-tooltip
                  v-if="role.builtIn"
                  title="内控保护：禁止删除系统内置 ADMIN 角色"
                >
                  <a-button size="small" danger disabled>删除</a-button>
                </a-tooltip>
                <a-tooltip
                  v-else-if="role.userCount > 0"
                  :title="`该角色仍绑定 ${role.userCount} 名员工，请先解绑后再删除`"
                >
                  <a-button size="small" danger disabled>删除</a-button>
                </a-tooltip>
                <a-popconfirm
                  v-else
                  :title="`确认删除角色「${role.roleName}」(${role.roleCode}) 吗？`"
                  ok-text="确认删除"
                  cancel-text="取消"
                  @confirm="handleDeleteRole(role)"
                >
                  <a-button size="small" danger>删除</a-button>
                </a-popconfirm>
              </div>
            </div>
          </a-col>
        </a-row>

        <!-- 角色权限审计对照表 -->
        <div class="table-section-title">角色治理明细台账</div>
        <a-table
          row-key="id"
          size="middle"
          :columns="tableColumns"
          :data-source="roles"
          :pagination="false"
          :scroll="{ x: 1120 }"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'roleName'">
              <span class="bold-navy">{{ record.roleName }}</span>
              <a-tag v-if="record.builtIn" color="gold" style="margin-left: 6px">内置</a-tag>
            </template>
            <template v-else-if="column.key === 'roleCode'">
              <code class="code-chip">{{ record.roleCode }}</code>
            </template>
            <template v-else-if="column.key === 'dataScope'">
              <a-tag :color="record.dataScope === 'ALL' ? 'gold' : 'blue'">
                {{ record.dataScope === 'ALL' ? 'ALL · 全行全局数据' : 'SELF · 个人管户隔离' }}
              </a-tag>
            </template>
            <template v-else-if="column.key === 'permCount'">
              <span class="mono-num">{{ record.permissions?.length || 0 }} / {{ totalPermCount }} 项</span>
            </template>
            <template v-else-if="column.key === 'updatedAt'">
              <span class="mono-num">{{ formatDateTime(record.updatedAt) }}</span>
            </template>
            <template v-else-if="column.key === 'action'">
              <a-button type="link" size="small" @click="openEditDrawer(record)">
                权限抽屉配置
              </a-button>
            </template>
          </template>
        </a-table>
      </a-spin>
    </div>

    <!-- 右侧权限矩阵与数据范围配置抽屉 -->
    <a-drawer
      v-model:open="drawerVisible"
      :title="isEdit ? `配置角色权限 — ${drawerForm.roleName}` : '新增自定义业务角色'"
      width="660"
      destroy-on-close
    >
      <a-alert
        v-if="isEdit && drawerBuiltIn"
        type="warning"
        show-icon
        class="drawer-alert"
        message="当前为系统内置 ADMIN 超级管理员角色，数据范围固定为 ALL 且核心全部功能权限受保护。"
      />
      <a-alert
        v-else-if="isEdit && drawerBoundUserCount > 0"
        type="info"
        show-icon
        class="drawer-alert"
        :message="`即时生效提示：该角色当前绑定 ${drawerBoundUserCount} 名在岗员工，保存变更后无需重新登录，员工下一次接口访问即按最新权限与数据范围执行拦截。`"
      />

      <a-form ref="roleFormRef" :model="drawerForm" :rules="roleRules" layout="vertical">
        <a-row :gutter="14">
          <a-col :span="12">
            <a-form-item label="角色中文名称" name="roleName">
              <a-input v-model:value="drawerForm.roleName" placeholder="如 私行财富主管" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="角色唯一编码 (大写英文)" name="roleCode">
              <a-input
                v-model:value="drawerForm.roleCode"
                :disabled="isEdit && drawerBuiltIn"
                placeholder="如 WEALTH_DIRECTOR"
              />
            </a-form-item>
          </a-col>
        </a-row>

        <a-form-item label="角色职责说明" name="remark">
          <a-textarea
            v-model:value="drawerForm.remark"
            :rows="2"
            placeholder="简述该角色的岗位定位、业务职责与内控边界"
          />
        </a-form-item>

        <!-- 数据权限范围单选卡片 -->
        <a-form-item label="数据可见范围 (Data Scope)" name="dataScope">
          <a-radio-group
            v-model:value="drawerForm.dataScope"
            :disabled="drawerBuiltIn"
            style="width: 100%"
          >
            <div class="scope-selector">
              <div
                class="scope-option-card"
                :class="{
                  active: drawerForm.dataScope === 'ALL',
                  disabled: drawerBuiltIn
                }"
                @click="!drawerBuiltIn && (drawerForm.dataScope = 'ALL')"
              >
                <div class="scope-opt-head">
                  <a-radio value="ALL">
                    <strong>ALL · 全行全局数据视野</strong>
                  </a-radio>
                </div>
                <div class="scope-opt-desc">
                  可统筹查看全行所有支行客户档案、商机池与流失预警，适用于管理员及营销管理岗
                </div>
              </div>

              <div
                class="scope-option-card"
                :class="{
                  active: drawerForm.dataScope === 'SELF',
                  disabled: drawerBuiltIn
                }"
                @click="!drawerBuiltIn && (drawerForm.dataScope = 'SELF')"
              >
                <div class="scope-opt-head">
                  <a-radio value="SELF">
                    <strong>SELF · 个人管户严格隔离</strong>
                  </a-radio>
                </div>
                <div class="scope-opt-desc">
                  强制仅可访问本人管户客户、名下跟进商机与流失挽留记录，防止跨客户经理撞单泄密
                </div>
              </div>
            </div>
          </a-radio-group>
        </a-form-item>

        <!-- 按模块分组勾选功能权限 -->
        <div class="perm-matrix-header">
          <div>
            <span class="perm-matrix-title">功能权限分组矩阵</span>
            <span class="perm-counter">
              已选 <strong>{{ drawerForm.permissions.length }}</strong> / {{ totalPermCount }} 项
            </span>
          </div>
          <a-space v-if="!drawerBuiltIn" :size="8">
            <a-button size="small" @click="selectAllPerms">全选全部</a-button>
            <a-button size="small" @click="clearAllPerms">清空</a-button>
          </a-space>
        </div>

        <div class="perm-groups-wrap">
          <div v-for="group in permissionDict" :key="group.groupCode" class="perm-group-box">
            <div class="perm-group-head">
              <div>
                <span class="group-cn">{{ group.groupName }}</span>
                <span class="group-en">{{ group.groupNameEn }}</span>
              </div>
              <a-checkbox
                :checked="isGroupAllChecked(group)"
                :indeterminate="isGroupIndeterminate(group)"
                :disabled="drawerBuiltIn"
                @change="(e) => toggleGroupPerms(group, e.target.checked)"
              >
                全选本模块
              </a-checkbox>
            </div>

            <div class="perm-items-grid">
              <label
                v-for="item in group.items"
                :key="item.code"
                class="perm-item-card"
                :class="{ checked: drawerForm.permissions.includes(item.code) }"
              >
                <a-checkbox
                  :checked="drawerForm.permissions.includes(item.code)"
                  :disabled="drawerBuiltIn"
                  @change="(e) => toggleSinglePerm(item.code, e.target.checked)"
                />
                <div class="perm-item-text">
                  <div class="perm-item-top">
                    <span class="perm-label">{{ item.label }}</span>
                    <code class="perm-code">{{ item.code }}</code>
                  </div>
                  <div class="perm-desc">{{ item.description }} · {{ item.labelEn }}</div>
                </div>
              </label>
            </div>
          </div>
        </div>
      </a-form>

      <template #footer>
        <div class="drawer-footer">
          <a-button @click="drawerVisible = false">取消</a-button>
          <a-button type="primary" :loading="saving" @click="submitRole">
            保存角色与权限配置
          </a-button>
        </div>
      </template>
    </a-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue';
import dayjs from 'dayjs';
import { message } from 'ant-design-vue';
import {
  ReloadOutlined,
  PlusOutlined,
  SettingOutlined,
  SafetyCertificateOutlined,
  TeamOutlined
} from '@ant-design/icons-vue';
import { useAuthStore } from '@/stores/auth';
import { systemApi } from '@/api/system';

const authStore = useAuthStore();

const loading = ref(false);
const saving = ref(false);
const roles = ref([]);
const permissionDict = ref([]);

const drawerVisible = ref(false);
const isEdit = ref(false);
const editingRoleId = ref(null);
const drawerBuiltIn = ref(false);
const drawerBoundUserCount = ref(0);
const roleFormRef = ref(null);

const drawerForm = reactive({
  roleCode: '',
  roleName: '',
  dataScope: 'SELF',
  remark: '',
  permissions: []
});

const roleRules = {
  roleName: [{ required: true, message: '请输入角色中文名称', trigger: 'blur' }],
  roleCode: [{ required: true, message: '请输入角色唯一编码', trigger: 'blur' }],
  dataScope: [{ required: true, message: '请选择数据可见范围', trigger: 'change' }]
};

const tableColumns = [
  { title: '角色名称', key: 'roleName', width: 175 },
  { title: '角色编码', key: 'roleCode', width: 165 },
  { title: '数据权限口径', key: 'dataScope', width: 185 },
  { title: '在岗人数', dataIndex: 'userCount', key: 'userCount', width: 95 },
  { title: '授权权限数', key: 'permCount', width: 120 },
  { title: '职责说明', dataIndex: 'remark', key: 'remark', width: 220, ellipsis: true },
  { title: '最近更新时间', key: 'updatedAt', width: 170 },
  { title: '操作', key: 'action', width: 145, fixed: 'right' }
];

const allPermCodes = computed(() =>
  permissionDict.value.flatMap((g) => (g.items || []).map((i) => i.code))
);

const totalPermCount = computed(() => allPermCodes.value.length || 15);

function formatDateTime(val) {
  if (!val) return '—';
  const d = dayjs(val);
  return d.isValid() ? d.format('YYYY-MM-DD HH:mm:ss') : String(val);
}

async function loadData() {
  loading.value = true;
  try {
    const [roleList, dictList] = await Promise.all([
      systemApi.getRoles(),
      systemApi.getPermissionDict()
    ]);
    roles.value = roleList || [];
    permissionDict.value = dictList || [];
  } finally {
    loading.value = false;
  }
}

function openCreateDrawer() {
  isEdit.value = false;
  editingRoleId.value = null;
  drawerBuiltIn.value = false;
  drawerBoundUserCount.value = 0;
  Object.assign(drawerForm, {
    roleCode: '',
    roleName: '',
    dataScope: 'SELF',
    remark: '',
    permissions: ['dashboard:view']
  });
  drawerVisible.value = true;
}

function openEditDrawer(role) {
  isEdit.value = true;
  editingRoleId.value = role.id;
  drawerBuiltIn.value = Boolean(role.builtIn);
  drawerBoundUserCount.value = Number(role.userCount || 0);
  Object.assign(drawerForm, {
    roleCode: role.roleCode,
    roleName: role.roleName,
    dataScope: role.dataScope || 'SELF',
    remark: role.remark || '',
    permissions: Array.isArray(role.permissions) ? [...role.permissions] : []
  });
  drawerVisible.value = true;
}

function isGroupAllChecked(group) {
  const codes = (group.items || []).map((i) => i.code);
  return codes.length > 0 && codes.every((c) => drawerForm.permissions.includes(c));
}

function isGroupIndeterminate(group) {
  const codes = (group.items || []).map((i) => i.code);
  const hit = codes.filter((c) => drawerForm.permissions.includes(c)).length;
  return hit > 0 && hit < codes.length;
}

function toggleGroupPerms(group, checked) {
  const codes = (group.items || []).map((i) => i.code);
  const set = new Set(drawerForm.permissions);
  if (checked) {
    codes.forEach((c) => set.add(c));
  } else {
    codes.forEach((c) => set.delete(c));
  }
  drawerForm.permissions = Array.from(set);
}

function toggleSinglePerm(code, checked) {
  const set = new Set(drawerForm.permissions);
  if (checked) {
    set.add(code);
  } else {
    set.delete(code);
  }
  drawerForm.permissions = Array.from(set);
}

function selectAllPerms() {
  drawerForm.permissions = [...allPermCodes.value];
}

function clearAllPerms() {
  drawerForm.permissions = [];
}

async function submitRole() {
  await roleFormRef.value?.validate();
  saving.value = true;
  try {
    const payload = {
      roleCode: drawerForm.roleCode.trim().toUpperCase(),
      roleName: drawerForm.roleName.trim(),
      dataScope: drawerForm.dataScope,
      remark: drawerForm.remark,
      permissions: drawerForm.permissions
    };
    if (isEdit.value) {
      await systemApi.updateRole(editingRoleId.value, payload);
      if (authStore.user?.roleId === editingRoleId.value) {
        await authStore.fetchMe();
      }
      message.success(
        drawerBoundUserCount.value > 0
          ? `角色权限已更新，对名下 ${drawerBoundUserCount.value} 名员工即时生效`
          : '角色配置已保存更新'
      );
    } else {
      await systemApi.createRole(payload);
      message.success(`自定义角色「${payload.roleName}」创建成功`);
    }
    drawerVisible.value = false;
    await loadData();
  } finally {
    saving.value = false;
  }
}

async function handleDeleteRole(role) {
  await systemApi.deleteRole(role.id);
  message.success(`角色「${role.roleName}」已安全移除`);
  await loadData();
}

onMounted(() => {
  loadData();
});
</script>

<style scoped>
.view-header {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  margin-bottom: 20px;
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
  max-width: 820px;
}

.role-cards-grid {
  margin-bottom: 24px;
}

.role-card {
  height: 100%;
  display: flex;
  flex-direction: column;
  padding: 18px 20px;
  border-radius: 12px;
  background: #fbfcfe;
  border: 1px solid #e4ebf5;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.role-card:hover {
  transform: translateY(-2px);
  border-color: #b8c9e4;
  box-shadow: 0 8px 20px rgba(11, 31, 58, 0.06);
}

.role-card.is-builtin {
  background: linear-gradient(180deg, #fffdf8 0%, #fbfcfe 100%);
  border-color: rgba(200, 155, 60, 0.36);
}

.role-card-top {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 12px;
}

.role-title-group {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.role-icon {
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
}

.role-icon.gold {
  background: rgba(200, 155, 60, 0.16);
  color: #9e7018;
}

.role-icon.blue {
  background: rgba(20, 73, 168, 0.1);
  color: #1449a8;
}

.role-name-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.role-name {
  font-size: 15.5px;
  font-weight: 700;
  color: #0b1f3a;
  white-space: nowrap;
}

.mini-tag {
  margin-inline-end: 0;
  font-size: 11px;
}

.role-code {
  font-size: 12px;
  font-family: Consolas, "SF Mono", monospace;
  color: #64748b;
}

.scope-badge {
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 600;
  white-space: nowrap;
}

.scope-badge.is-all {
  background: rgba(200, 155, 60, 0.16);
  color: #966912;
}

.scope-badge.is-self {
  background: rgba(20, 73, 168, 0.1);
  color: #1449a8;
}

.role-remark {
  flex: 1;
  margin: 0 0 14px;
  font-size: 12.5px;
  line-height: 1.55;
  color: #475569;
}

.role-metrics {
  display: flex;
  align-items: center;
  padding: 10px 14px;
  margin-bottom: 14px;
  border-radius: 8px;
  background: #f2f6fc;
}

.metric-box {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.metric-divider {
  width: 1px;
  height: 26px;
  background: #dbe4f0;
  margin: 0 14px;
}

.metric-label {
  font-size: 11.5px;
  color: #64748b;
}

.metric-val {
  font-size: 16px;
  font-weight: 700;
  color: #0b1f3a;
  font-variant-numeric: tabular-nums;
}

.metric-val small {
  font-size: 11.5px;
  font-weight: 400;
  color: #64748b;
}

.role-card-actions {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-top: 10px;
  border-top: 1px dashed #e4ebf5;
}

.table-section-title {
  font-size: 14.5px;
  font-weight: 700;
  color: #0b1f3a;
  margin-bottom: 10px;
}

.bold-navy {
  font-weight: 600;
  color: #0b1f3a;
}

.code-chip {
  padding: 2px 7px;
  border-radius: 4px;
  background: #eef2f8;
  color: #1e293b;
  font-family: Consolas, "SF Mono", monospace;
  font-size: 12px;
}

.mono-num {
  font-family: Consolas, "SF Mono", monospace;
  font-variant-numeric: tabular-nums;
  font-size: 12.5px;
  color: #334155;
}

/* 右侧权限配置抽屉 */
.drawer-alert {
  margin-bottom: 16px;
}

.scope-selector {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.scope-option-card {
  padding: 12px 14px;
  border-radius: 10px;
  border: 1px solid #dce4f0;
  background: #f9fbfe;
  cursor: pointer;
  transition: border-color 0.2s ease, background 0.2s ease;
}

.scope-option-card.active {
  border-color: #1449a8;
  background: #f0f6ff;
}

.scope-option-card.disabled {
  cursor: not-allowed;
  opacity: 0.85;
}

.scope-opt-head {
  margin-bottom: 4px;
}

.scope-opt-desc {
  font-size: 12px;
  line-height: 1.5;
  color: #64748b;
  padding-left: 24px;
}

.perm-matrix-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin: 4px 0 12px;
}

.perm-matrix-title {
  font-size: 14px;
  font-weight: 700;
  color: #0b1f3a;
  margin-right: 10px;
}

.perm-counter {
  font-size: 12.5px;
  color: #64748b;
}

.perm-groups-wrap {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.perm-group-box {
  border: 1px solid #e3ebf5;
  border-radius: 10px;
  overflow: hidden;
}

.perm-group-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 9px 14px;
  background: #f3f7fd;
  border-bottom: 1px solid #e3ebf5;
}

.group-cn {
  font-size: 13.5px;
  font-weight: 700;
  color: #0b1f3a;
  margin-right: 8px;
}

.group-en {
  font-size: 11.5px;
  color: #64748b;
}

.perm-items-grid {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 12px 14px;
  background: #ffffff;
}

.perm-item-card {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 8px;
  border: 1px solid #edf2f8;
  cursor: pointer;
  transition: background 0.15s ease, border-color 0.15s ease;
}

.perm-item-card:hover {
  background: #f8fbff;
}

.perm-item-card.checked {
  background: #f4f8ff;
  border-color: #c5d9f8;
}

.perm-item-text {
  flex: 1;
  min-width: 0;
}

.perm-item-top {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}

.perm-label {
  font-size: 13px;
  font-weight: 600;
  color: #1e293b;
}

.perm-code {
  font-size: 11px;
  font-family: Consolas, "SF Mono", monospace;
  color: #1449a8;
  background: rgba(20, 73, 168, 0.08);
  padding: 1px 6px;
  border-radius: 4px;
}

.perm-desc {
  margin-top: 2px;
  font-size: 11.5px;
  color: #64748b;
}

.drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

@media (max-width: 640px) {
  .scope-selector {
    grid-template-columns: 1fr;
  }
}
</style>
