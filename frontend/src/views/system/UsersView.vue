<template>
  <div class="system-users-page">
    <div class="page-card">
      <!-- 页头与操作区 -->
      <div class="view-header">
        <div>
          <h2 class="view-title">员工账号与支行归属管理</h2>
          <p class="view-subtitle">
            统一管理行内管理人员及一线客户经理登录凭证、所属支行网点与 RBAC 角色绑定，所有变更实时纳入内控审计日志
          </p>
        </div>
        <a-space>
          <a-button @click="fetchUsers">
            <template #icon><ReloadOutlined /></template>
            刷新
          </a-button>
          <a-button
            v-if="authStore.hasPerm('system:user')"
            type="primary"
            @click="openCreateModal"
          >
            <template #icon><UserAddOutlined /></template>
            新增员工账号
          </a-button>
        </a-space>
      </div>

      <!-- 多条件筛选栏 -->
      <div class="filter-bar">
        <a-input
          v-model:value="filters.keyword"
          placeholder="搜索用户名 / 员工姓名 / 手机号 / 支行"
          allow-clear
          style="width: 260px"
          @pressEnter="handleSearch"
        >
          <template #prefix><SearchOutlined style="color: #94a3b8" /></template>
        </a-input>

        <a-select
          v-model:value="filters.roleId"
          placeholder="全部系统角色"
          allow-clear
          style="width: 170px"
          @change="handleSearch"
        >
          <a-select-option v-for="role in roleOptions" :key="role.id" :value="role.id">
            {{ role.roleName }}
          </a-select-option>
        </a-select>

        <a-select
          v-model:value="filters.status"
          placeholder="账号状态"
          allow-clear
          style="width: 130px"
          @change="handleSearch"
        >
          <a-select-option :value="1">启用中</a-select-option>
          <a-select-option :value="0">已禁用</a-select-option>
        </a-select>

        <a-button type="primary" @click="handleSearch">查询</a-button>
        <a-button @click="handleReset">重置</a-button>
      </div>

      <!-- 员工账号表格 -->
      <a-table
        row-key="id"
        size="middle"
        :columns="columns"
        :data-source="userList"
        :loading="loading"
        :pagination="pagination"
        :scroll="{ x: 1260 }"
        @change="handleTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'employee'">
            <div class="emp-cell">
              <div class="emp-avatar">{{ (record.realName || record.username || 'U').slice(0, 1) }}</div>
              <div>
                <div class="emp-name-line">
                  <span class="emp-realname">{{ record.realName }}</span>
                  <a-tag v-if="isSelf(record)" color="gold" class="self-tag">当前本人</a-tag>
                </div>
                <div class="emp-username">@{{ record.username }}</div>
              </div>
            </div>
          </template>

          <template v-else-if="column.key === 'role'">
            <div class="role-cell">
              <a-tag :color="roleTagColor(record.roleCode)">{{ record.roleName }}</a-tag>
              <span class="scope-hint" :class="record.dataScope === 'ALL' ? 'is-all' : 'is-self'">
                {{ record.dataScope === 'ALL' ? '全行视野' : '管户隔离' }}
              </span>
            </div>
          </template>

          <template v-else-if="column.key === 'phone'">
            <div v-if="record.phone || record.phoneMasked" class="phone-cell">
              <span class="mono-text">
                {{ revealedPhones[record.id] ? record.phone : (record.phoneMasked || record.phone) }}
              </span>
              <a-tooltip
                v-if="authStore.hasPerm('customer:phone:plain') && record.phone"
                :title="revealedPhones[record.id] ? '隐藏明文号码' : '查看完整号码'"
              >
                <a-button type="text" size="small" class="eye-btn" @click="togglePhone(record.id)">
                  <EyeInvisibleOutlined v-if="revealedPhones[record.id]" />
                  <EyeOutlined v-else />
                </a-button>
              </a-tooltip>
            </div>
            <span v-else class="muted-dash">—</span>
          </template>

          <template v-else-if="column.key === 'status'">
            <a-tooltip :title="isSelf(record) ? '内控安全保护：禁止禁用当前登录本人账号' : ''">
              <a-switch
                :checked="record.status === 1"
                :disabled="isSelf(record) || statusUpdatingId === record.id"
                checked-children="启用"
                un-checked-children="禁用"
                @change="(checked) => handleStatusToggle(record, checked)"
              />
            </a-tooltip>
          </template>

          <template v-else-if="column.key === 'createdAt'">
            <span class="mono-text">{{ formatDateTime(record.createdAt) }}</span>
          </template>

          <template v-else-if="column.key === 'actions'">
            <a-space :size="4">
              <a-button type="link" size="small" @click="openEditModal(record)">
                编辑
              </a-button>
              <a-button type="link" size="small" @click="openResetPwdModal(record)">
                重置密码
              </a-button>
              <a-tooltip v-if="isSelf(record)" title="内控安全保护：禁止删除当前登录本人账号">
                <a-button type="link" size="small" danger disabled>删除</a-button>
              </a-tooltip>
              <a-popconfirm
                v-else
                :title="`确定注销员工「${record.realName}」(${record.username}) 吗？`"
                ok-text="确认注销"
                cancel-text="取消"
                @confirm="handleDeleteUser(record)"
              >
                <a-button type="link" size="small" danger>删除</a-button>
              </a-popconfirm>
            </a-space>
          </template>
        </template>
      </a-table>
    </div>

    <!-- 新增 / 编辑员工弹窗 -->
    <a-modal
      v-model:open="formModalVisible"
      :title="isEditMode ? '编辑员工档案与角色归属' : '新增行内员工账号'"
      :confirm-loading="submitting"
      width="540px"
      destroy-on-close
      @ok="submitUserForm"
    >
      <a-alert
        v-if="!isEditMode"
        type="info"
        show-icon
        class="modal-tip"
        message="密码将通过 BCrypt 强哈希加盐落库；启用状态的员工将自动同步至全系统客户经理指派下拉列表。"
      />
      <a-alert
        v-else-if="editingSelf"
        type="warning"
        show-icon
        class="modal-tip"
        message="您正在编辑当前登录管理员本人档案，系统已锁定角色降级与禁用开关以防误锁系统。"
      />

      <a-form ref="userFormRef" :model="userForm" :rules="userFormRules" layout="vertical">
        <a-row :gutter="14">
          <a-col :span="12">
            <a-form-item label="登录用户名" name="username">
              <a-input
                v-model:value="userForm.username"
                :disabled="isEditMode"
                placeholder="如 rm_zhang"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="员工真实姓名" name="realName">
              <a-input v-model:value="userForm.realName" placeholder="请输入真实姓名" />
            </a-form-item>
          </a-col>
        </a-row>

        <a-form-item v-if="!isEditMode" label="初始登录密码" name="password">
          <a-input-password
            v-model:value="userForm.password"
            placeholder="不少于 6 位，演示环境推荐 123456"
          />
        </a-form-item>

        <a-row :gutter="14">
          <a-col :span="12">
            <a-form-item label="所属支行 / 部门" name="branchName">
              <a-auto-complete
                v-model:value="userForm.branchName"
                :options="branchPresetOptions"
                placeholder="如 上海陆家嘴支行"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="联系电话" name="phone">
              <a-input v-model:value="userForm.phone" placeholder="11 位手机号码" />
            </a-form-item>
          </a-col>
        </a-row>

        <a-row :gutter="14">
          <a-col :span="14">
            <a-form-item label="绑定系统角色" name="roleId">
              <a-select
                v-model:value="userForm.roleId"
                :disabled="editingSelf && authStore.user?.roleCode === 'ADMIN'"
                placeholder="请选择员工角色"
              >
                <a-select-option v-for="r in roleOptions" :key="r.id" :value="r.id">
                  {{ r.roleName }} ({{ r.dataScope === 'ALL' ? '全行数据' : '管户隔离' }})
                </a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col :span="10">
            <a-form-item label="账号状态" name="status">
              <a-radio-group v-model:value="userForm.status" :disabled="editingSelf">
                <a-radio :value="1">正常启用</a-radio>
                <a-radio :value="0">暂停禁用</a-radio>
              </a-radio-group>
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
    </a-modal>

    <!-- 重置密码弹窗 -->
    <a-modal
      v-model:open="pwdModalVisible"
      :title="`重置登录密码 — ${pwdTargetUser?.realName || ''} (@${pwdTargetUser?.username || ''})`"
      :confirm-loading="pwdSubmitting"
      width="440px"
      destroy-on-close
      @ok="submitResetPassword"
    >
      <a-alert
        type="warning"
        show-icon
        class="modal-tip"
        message="重置后新密码立即生效，原密码失效；本次操作将自动记录至内控审计日志。"
      />
      <a-form ref="pwdFormRef" :model="pwdForm" :rules="pwdFormRules" layout="vertical">
        <a-form-item label="设置新登录密码" name="newPassword">
          <a-input-password v-model:value="pwdForm.newPassword" placeholder="请输入至少 6 位新密码" />
        </a-form-item>
        <div class="quick-pwd-bar">
          <span>快捷填入：</span>
          <a-button size="small" @click="pwdForm.newPassword = '123456'">演示默认密码 (123456)</a-button>
          <a-button size="small" @click="generateStrongPwd">生成随机合规密码</a-button>
        </div>
      </a-form>
    </a-modal>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue';
import dayjs from 'dayjs';
import { message } from 'ant-design-vue';
import {
  ReloadOutlined,
  UserAddOutlined,
  SearchOutlined,
  EyeOutlined,
  EyeInvisibleOutlined
} from '@ant-design/icons-vue';
import { useAuthStore } from '@/stores/auth';
import { systemApi } from '@/api/system';

const authStore = useAuthStore();

const loading = ref(false);
const statusUpdatingId = ref(null);
const userList = ref([]);
const roleOptions = ref([]);
const revealedPhones = reactive({});

const filters = reactive({
  keyword: '',
  roleId: undefined,
  status: undefined
});

const pagination = reactive({
  current: 1,
  pageSize: 10,
  total: 0,
  showSizeChanger: true,
  showTotal: (total) => `共 ${total} 名员工账号`
});

const branchPresetOptions = [
  { value: '总行科技运营部' },
  { value: '总行公司与零售营销部' },
  { value: '上海陆家嘴支行' },
  { value: '北京金融街支行' },
  { value: '深圳福田私人银行中心' },
  { value: '成都高新科技支行' },
  { value: '武汉江汉路支行' }
];

const columns = [
  { title: '员工姓名 / 账号', key: 'employee', width: 210 },
  { title: '所属支行 / 部门', dataIndex: 'branchName', key: 'branchName', width: 180 },
  { title: '系统角色与数据范围', key: 'role', width: 245 },
  { title: '联系电话', key: 'phone', width: 165 },
  { title: '启用状态', key: 'status', width: 135 },
  { title: '建档时间', key: 'createdAt', width: 175 },
  { title: '操作', key: 'actions', width: 200, fixed: 'right' }
];

// 新增 / 编辑弹窗状态
const formModalVisible = ref(false);
const isEditMode = ref(false);
const editingUserId = ref(null);
const submitting = ref(false);
const userFormRef = ref(null);

const userForm = reactive({
  username: '',
  password: '',
  realName: '',
  branchName: '上海陆家嘴支行',
  phone: '',
  roleId: undefined,
  status: 1
});

const editingSelf = computed(
  () => isEditMode.value && editingUserId.value === authStore.user?.userId
);

const userFormRules = {
  username: [
    { required: true, message: '请输入登录用户名', trigger: 'blur' },
    { min: 3, max: 50, message: '用户名长度需在 3~50 个字符之间', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入初始登录密码', trigger: 'blur' },
    { min: 6, max: 50, message: '登录密码不能少于 6 位', trigger: 'blur' }
  ],
  realName: [{ required: true, message: '请输入员工真实姓名', trigger: 'blur' }],
  roleId: [{ required: true, message: '请选择绑定的系统角色', trigger: 'change' }]
};

// 重置密码弹窗状态
const pwdModalVisible = ref(false);
const pwdSubmitting = ref(false);
const pwdTargetUser = ref(null);
const pwdFormRef = ref(null);
const pwdForm = reactive({ newPassword: '' });
const pwdFormRules = {
  newPassword: [
    { required: true, message: '请输入新登录密码', trigger: 'blur' },
    { min: 6, max: 50, message: '密码长度不能少于 6 位', trigger: 'blur' }
  ]
};

function isSelf(record) {
  return record && record.id === authStore.user?.userId;
}

function roleTagColor(code) {
  if (code === 'ADMIN') return 'gold';
  if (code === 'SALES_MANAGER') return 'geekblue';
  if (code === 'ACCOUNT_MANAGER') return 'blue';
  return 'cyan';
}

function formatDateTime(val) {
  if (!val) return '—';
  const d = dayjs(val);
  return d.isValid() ? d.format('YYYY-MM-DD HH:mm:ss') : String(val);
}

function togglePhone(id) {
  revealedPhones[id] = !revealedPhones[id];
}

async function fetchRoles() {
  if (!authStore.hasPerm('system:role')) return;
  try {
    roleOptions.value = (await systemApi.getRoles()) || [];
  } catch {
    // 忽略非角色管理权限异常
  }
}

async function fetchUsers() {
  loading.value = true;
  try {
    const res = await systemApi.getUsers({
      pageNum: pagination.current,
      pageSize: pagination.pageSize,
      keyword: filters.keyword || undefined,
      roleId: filters.roleId,
      status: filters.status
    });
    userList.value = res?.records || [];
    pagination.total = Number(res?.total || 0);
  } finally {
    loading.value = false;
  }
}

function handleSearch() {
  pagination.current = 1;
  fetchUsers();
}

function handleReset() {
  filters.keyword = '';
  filters.roleId = undefined;
  filters.status = undefined;
  pagination.current = 1;
  fetchUsers();
}

function handleTableChange(pag) {
  pagination.current = pag.current;
  pagination.pageSize = pag.pageSize;
  fetchUsers();
}

function openCreateModal() {
  isEditMode.value = false;
  editingUserId.value = null;
  Object.assign(userForm, {
    username: '',
    password: '',
    realName: '',
    branchName: '上海陆家嘴支行',
    phone: '',
    roleId: roleOptions.value.find((r) => r.roleCode === 'ACCOUNT_MANAGER')?.id || roleOptions.value[0]?.id,
    status: 1
  });
  formModalVisible.value = true;
}

function openEditModal(record) {
  isEditMode.value = true;
  editingUserId.value = record.id;
  Object.assign(userForm, {
    username: record.username,
    password: '******',
    realName: record.realName,
    branchName: record.branchName || '',
    phone: record.phone || '',
    roleId: record.roleId,
    status: record.status
  });
  formModalVisible.value = true;
}

async function submitUserForm() {
  await userFormRef.value?.validate();
  submitting.value = true;
  try {
    if (isEditMode.value) {
      await systemApi.updateUser(editingUserId.value, {
        realName: userForm.realName,
        branchName: userForm.branchName,
        phone: userForm.phone,
        roleId: userForm.roleId,
        status: userForm.status
      });
      message.success('员工档案与角色配置已更新');
    } else {
      await systemApi.createUser({
        username: userForm.username,
        password: userForm.password,
        realName: userForm.realName,
        branchName: userForm.branchName,
        phone: userForm.phone,
        roleId: userForm.roleId,
        status: userForm.status
      });
      message.success(`员工账号 ${userForm.username} 创建成功`);
    }
    formModalVisible.value = false;
    await fetchUsers();
  } finally {
    submitting.value = false;
  }
}

async function handleStatusToggle(record, checked) {
  const nextStatus = checked ? 1 : 0;
  statusUpdatingId.value = record.id;
  try {
    await systemApi.updateUserStatus(record.id, nextStatus);
    record.status = nextStatus;
    message.success(nextStatus === 1 ? `已启用账号 ${record.realName}` : `已暂停账号 ${record.realName}`);
  } finally {
    statusUpdatingId.value = null;
  }
}

function openResetPwdModal(record) {
  pwdTargetUser.value = record;
  pwdForm.newPassword = '';
  pwdModalVisible.value = true;
}

function generateStrongPwd() {
  const suffix = Math.floor(1000 + Math.random() * 9000);
  pwdForm.newPassword = `Bank#${suffix}Crm`;
  message.info(`已生成合规密码：${pwdForm.newPassword}`);
}

async function submitResetPassword() {
  await pwdFormRef.value?.validate();
  pwdSubmitting.value = true;
  try {
    await systemApi.resetUserPassword(pwdTargetUser.value.id, pwdForm.newPassword);
    message.success(`员工「${pwdTargetUser.value.realName}」登录密码重置成功`);
    pwdModalVisible.value = false;
  } finally {
    pwdSubmitting.value = false;
  }
}

async function handleDeleteUser(record) {
  await systemApi.deleteUser(record.id);
  message.success(`员工「${record.realName}」已注销`);
  if (userList.value.length === 1 && pagination.current > 1) {
    pagination.current -= 1;
  }
  await fetchUsers();
}

onMounted(async () => {
  await Promise.all([fetchRoles(), fetchUsers()]);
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

.emp-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.emp-avatar {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: linear-gradient(135deg, #0b1f3a, #1d4e89);
  color: #f3d689;
  font-weight: 700;
  font-size: 14px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.emp-name-line {
  display: flex;
  align-items: center;
  gap: 6px;
}

.emp-realname {
  font-weight: 600;
  color: #0b1f3a;
}

.self-tag {
  margin-inline-end: 0;
  font-size: 11px;
  line-height: 18px;
}

.emp-username {
  font-size: 12px;
  color: #64748b;
  font-family: Consolas, "SF Mono", monospace;
}

.role-cell {
  display: flex;
  align-items: center;
  gap: 6px;
}

.scope-hint {
  font-size: 11.5px;
  padding: 1px 7px;
  border-radius: 999px;
  font-weight: 500;
}

.scope-hint.is-all {
  background: rgba(200, 155, 60, 0.14);
  color: #9a6e15;
}

.scope-hint.is-self {
  background: rgba(20, 73, 168, 0.08);
  color: #1449a8;
}

.phone-cell {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.mono-text {
  font-family: Consolas, "SF Mono", monospace;
  font-variant-numeric: tabular-nums;
  font-size: 13px;
  color: #334155;
}

.eye-btn {
  color: #64748b;
  padding: 0 4px;
}

.muted-dash {
  color: #cbd5e1;
}

.modal-tip {
  margin-bottom: 16px;
}

.quick-pwd-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  color: #64748b;
}
</style>
