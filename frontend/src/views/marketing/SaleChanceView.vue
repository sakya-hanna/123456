<template>
  <div class="marketing-page">
    <!-- 顶部状态统计胶囊栏 -->
    <div class="stat-pills-bar">
      <div
        v-for="pill in statPills"
        :key="pill.key"
        class="stat-pill"
        :class="[{ active: activePillKey === pill.key }, `tone-${pill.tone}`]"
        @click="selectStatPill(pill)"
      >
        <span class="pill-dot"></span>
        <span class="pill-label">{{ pill.label }}</span>
        <span class="pill-count">{{ pill.count }}</span>
      </div>

      <div class="high-value-tip" v-if="stats.highValueCount > 0">
        <CrownOutlined />
        <span>当前有 <b>{{ stats.highValueCount }}</b> 笔高价值重点商机待重点推进</span>
      </div>
    </div>

    <div class="page-card">
      <!-- 页头与主操作 -->
      <div class="section-header">
        <div>
          <div class="section-title">商业银行营销商机台账</div>
          <div class="section-sub">
            全流程管控潜在对公与零售高净值商机线索，支持防撞单核验与 CAS 乐观锁专人派单
          </div>
        </div>
        <a-space>
          <a-button @click="reloadAll" :loading="loading">
            <template #icon><ReloadOutlined /></template>
            刷新
          </a-button>
          <a-button
            v-if="auth.hasPerm('marketing:chance:edit')"
            type="primary"
            @click="openCreateModal"
          >
            <template #icon><PlusOutlined /></template>
            录入营销机会
          </a-button>
        </a-space>
      </div>

      <!-- 多条件筛选栏 -->
      <div class="filter-bar">
        <a-input
          v-model:value="filters.customerName"
          placeholder="潜在客户名称"
          allow-clear
          style="width: 190px"
          @pressEnter="handleSearch"
        />
        <a-select
          v-model:value="filters.chanceSource"
          placeholder="机会来源"
          allow-clear
          style="width: 136px"
        >
          <a-select-option v-for="src in BANK_CHANCE_SOURCES" :key="src" :value="src">
            {{ src }}
          </a-select-option>
        </a-select>
        <a-select
          v-model:value="filters.customerLevel"
          placeholder="拟定客户等级"
          allow-clear
          style="width: 152px"
        >
          <a-select-option v-for="lvl in BANK_CUSTOMER_LEVELS" :key="lvl" :value="lvl">
            {{ lvl }}
          </a-select-option>
        </a-select>
        <a-auto-complete
          v-model:value="filters.region"
          :options="regionAutoOptions"
          placeholder="所在地区（如上海）"
          allow-clear
          style="width: 156px"
        />
        <a-select
          v-model:value="filters.assignStatus"
          placeholder="指派状态"
          allow-clear
          style="width: 126px"
        >
          <a-select-option :value="0">未指派</a-select-option>
          <a-select-option :value="1">已指派</a-select-option>
        </a-select>
        <a-select
          v-model:value="filters.devStatus"
          placeholder="开发状态"
          allow-clear
          style="width: 146px"
        >
          <a-select-option :value="0">待启动</a-select-option>
          <a-select-option :value="1">跟进开发中</a-select-option>
          <a-select-option :value="2">开发成功</a-select-option>
          <a-select-option :value="3">开发失败</a-select-option>
        </a-select>
        <a-space>
          <a-button type="primary" ghost @click="handleSearch">
            <template #icon><SearchOutlined /></template>
            筛选
          </a-button>
          <a-button @click="resetFilters">重置</a-button>
        </a-space>
      </div>

      <!-- 商机数据表 -->
      <a-table
        row-key="id"
        :columns="columns"
        :data-source="records"
        :loading="loading"
        :pagination="paginationConfig"
        :scroll="{ x: 1180 }"
        size="middle"
        @change="onTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'customerInfo'">
            <div class="cust-cell">
              <div class="cust-name-row">
                <span class="cust-name">{{ record.customerName }}</span>
                <span v-if="record.highValue && record.devStatus < 2" class="vip-chip">重点高潜</span>
              </div>
              <div class="chance-summary" :title="record.summary">{{ record.summary }}</div>
              <div v-if="record.convertedCustomerNo" class="converted-row">
                <a-tag color="success" class="mono-tag" @click="goCustomerPage(record.convertedCustomerNo)">
                  已建档 {{ record.convertedCustomerNo }}
                </a-tag>
              </div>
            </div>
          </template>

          <template v-else-if="column.key === 'levelAndRegion'">
            <div class="meta-stack">
              <div>
                <a-tag :color="levelColor(record.customerLevel)">{{ record.customerLevel }}</a-tag>
              </div>
              <div class="sub-line">{{ record.region }} · {{ record.chanceSource }}</div>
            </div>
          </template>

          <template v-else-if="column.key === 'contact'">
            <div class="meta-stack">
              <div class="contact-person">{{ record.contactName || '未登记联系人' }}</div>
              <div class="phone-line">
                <span class="mono-num">
                  {{ unlockedPhones[record.id] || record.maskedPhone || '-' }}
                </span>
                <a-tooltip
                  v-if="auth.hasPerm('customer:phone:plain')"
                  :title="unlockedPhones[record.id] ? '隐藏完整号码' : '授权查看完整号码'"
                >
                  <a-button
                    type="link"
                    size="small"
                    class="eye-btn"
                    @click="togglePlainPhone(record)"
                  >
                    <EyeInvisibleOutlined v-if="unlockedPhones[record.id]" />
                    <EyeOutlined v-else />
                  </a-button>
                </a-tooltip>
              </div>
            </div>
          </template>

          <template v-else-if="column.key === 'successRate'">
            <div class="rate-box">
              <a-progress
                :percent="record.successRate || 0"
                size="small"
                :stroke-color="rateStrokeColor(record.successRate)"
              />
            </div>
          </template>

          <template v-else-if="column.key === 'statusAndOwner'">
            <div class="meta-stack">
              <div class="status-badges">
                <a-tag :color="record.assignStatus === 1 ? 'blue' : 'orange'">
                  {{ record.assignStatus === 1 ? '已指派' : '待指派' }}
                </a-tag>
                <a-tag :color="devMeta(record.devStatus).color">
                  {{ devMeta(record.devStatus).label }}
                </a-tag>
              </div>
              <div class="sub-line" v-if="record.assignStatus === 1">
                管户跟进：<b>{{ record.assigneeName }}</b>
                <span v-if="record.devPlanCount">（{{ record.devPlanCount }}条计划）</span>
              </div>
              <div class="sub-line" v-else>
                线索录入：{{ record.creatorName }} · {{ formatDateTime(record.createdAt) }}
              </div>
            </div>
          </template>

          <template v-else-if="column.key === 'actions'">
            <a-space :size="4" wrap>
              <a-button
                v-if="auth.hasPerm('marketing:chance:assign') && !isArchived(record)"
                type="link"
                size="small"
                @click="openAssignModal(record)"
              >
                {{ record.assignStatus === 1 ? '改派' : '指派' }}
              </a-button>

              <a-button
                v-if="auth.hasPerm('marketing:plan:manage') && record.assignStatus === 1"
                type="link"
                size="small"
                @click="goDevPlan(record)"
              >
                跟进计划
              </a-button>

              <a-button
                v-if="auth.hasPerm('marketing:chance:edit') && !isArchived(record)"
                type="link"
                size="small"
                @click="openEditModal(record)"
              >
                编辑
              </a-button>

              <a-popconfirm
                v-if="auth.hasPerm('marketing:chance:delete') && record.assignStatus === 0"
                title="确认删除该未指派商机？删除后不可恢复。"
                ok-text="确认删除"
                cancel-text="取消"
                @confirm="handleDelete(record)"
              >
                <a-button type="link" danger size="small">删除</a-button>
              </a-popconfirm>

              <a-tooltip v-if="isArchived(record) && record.archiveRemark" :title="record.archiveRemark">
                <span class="archived-hint">归档说明</span>
              </a-tooltip>
            </a-space>
          </template>
        </template>
      </a-table>
    </div>

    <!-- 新增 / 编辑营销机会弹窗 -->
    <a-modal
      v-model:open="formModalOpen"
      :title="editingId ? '编辑银行营销机会' : '录入新营销商机'"
      width="680px"
      :confirm-loading="saving"
      ok-text="保存商机"
      cancel-text="取消"
      @ok="submitChanceForm"
    >
      <a-alert
        v-if="collisionInfo.hasCollision"
        type="warning"
        show-icon
        class="collision-alert"
        message="防撞单合规提醒：检测到关联存量客户或在途商机"
      >
        <template #description>
          <ul class="collision-list">
            <li v-for="(warn, idx) in collisionInfo.warnings" :key="idx">{{ warn }}</li>
          </ul>
        </template>
      </a-alert>

      <a-form ref="formRef" layout="vertical" :model="chanceForm" :rules="formRules">
        <a-row :gutter="16">
          <a-col :span="14">
            <a-form-item label="潜在客户名称（企业全称或个人姓名）" name="customerName">
              <a-input
                v-model:value="chanceForm.customerName"
                placeholder="例如：长三角智造科技有限公司 / 林致远"
                @blur="triggerCollisionCheck"
              />
            </a-form-item>
          </a-col>
          <a-col :span="10">
            <a-form-item label="机会来源" name="chanceSource">
              <a-select v-model:value="chanceForm.chanceSource" placeholder="请选择来源渠道">
                <a-select-option v-for="src in BANK_CHANCE_SOURCES" :key="src" :value="src">
                  {{ src }}
                </a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
        </a-row>

        <a-row :gutter="16">
          <a-col :span="8">
            <a-form-item label="联系人姓名" name="contactName">
              <a-input v-model:value="chanceForm.contactName" placeholder="主对接人姓名" />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item label="联系电话" name="phone">
              <a-input
                v-model:value="chanceForm.phone"
                placeholder="手机或固话号码"
                @blur="triggerCollisionCheck"
              />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item label="所在地区" name="region">
              <a-auto-complete
                v-model:value="chanceForm.region"
                :options="regionAutoOptions"
                placeholder="如：华东-上海"
              />
            </a-form-item>
          </a-col>
        </a-row>

        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="拟定客户等级" name="customerLevel">
              <a-select v-model:value="chanceForm.customerLevel">
                <a-select-option v-for="lvl in BANK_CUSTOMER_LEVELS" :key="lvl" :value="lvl">
                  {{ lvl }}
                </a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="预计成功几率 (%)" name="successRate">
              <div class="slider-input-row">
                <a-slider v-model:value="chanceForm.successRate" :min="0" :max="100" class="flex-slider" />
                <a-form-item-rest>
                  <a-input-number v-model:value="chanceForm.successRate" :min="0" :max="100" style="width: 78px" />
                </a-form-item-rest>
              </div>
            </a-form-item>
          </a-col>
        </a-row>

        <a-form-item label="商机业务概要" name="summary">
          <a-input
            v-model:value="chanceForm.summary"
            placeholder="简明描述意向金融产品与规模，如：3000万对公授信与代发薪合作"
          />
        </a-form-item>

        <a-form-item label="机会背景与需求详述" name="description">
          <a-textarea
            v-model:value="chanceForm.description"
            :rows="3"
            placeholder="补充客户资产实力、融资用途、现有主办行情况及切入点..."
          />
        </a-form-item>
      </a-form>
    </a-modal>

    <!-- 管理员 / 销售经理专属指派弹窗（携带 version 乐观锁） -->
    <a-modal
      v-model:open="assignModalOpen"
      title="营销商机专人指派"
      width="500px"
      :confirm-loading="assignSaving"
      ok-text="确认指派"
      cancel-text="取消"
      @ok="submitAssign"
    >
      <div v-if="assignTarget" class="assign-summary-box">
        <div class="assign-cust">{{ assignTarget.customerName }}</div>
        <div class="assign-desc">{{ assignTarget.summary }}</div>
        <div class="assign-tags">
          <a-tag :color="levelColor(assignTarget.customerLevel)">{{ assignTarget.customerLevel }}</a-tag>
          <a-tag>{{ assignTarget.region }}</a-tag>
          <span class="version-badge">乐观锁版本 v{{ assignForm.version }}</span>
        </div>
      </div>

      <a-form layout="vertical" style="margin-top: 16px">
        <a-form-item label="选择负责跟进的客户经理" required>
          <a-select
            v-model:value="assignForm.assigneeId"
            placeholder="请选择管户客户经理"
            show-search
            option-filter-prop="label"
            :loading="managersLoading"
          >
            <a-select-option
              v-for="mgr in managerOptions"
              :key="mgr.id"
              :value="mgr.id"
              :label="`${mgr.realName} ${mgr.branchName || ''}`"
            >
              <div class="mgr-option">
                <span class="mgr-name">{{ mgr.realName }}</span>
                <span class="mgr-meta">{{ mgr.branchName || '总行营业部' }} · {{ mgr.roleName }}</span>
              </div>
            </a-select-option>
          </a-select>
        </a-form-item>
        <div class="assign-tip">
          指派提交时将校验数据版本号防止双主管并发重派；指派成功后商机自动转入「跟进开发中」状态并记入合规审计日志。
        </div>
      </a-form>
    </a-modal>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import dayjs from 'dayjs';
import { message } from 'ant-design-vue';
import {
  CrownOutlined,
  EyeInvisibleOutlined,
  EyeOutlined,
  PlusOutlined,
  ReloadOutlined,
  SearchOutlined
} from '@ant-design/icons-vue';
import { useAuthStore } from '@/stores/auth';
import {
  BANK_CHANCE_SOURCES,
  BANK_CUSTOMER_LEVELS,
  BANK_REGION_OPTIONS,
  DEV_STATUS_META,
  LEVEL_TAG_META,
  marketingApi
} from '@/api/marketing';

const auth = useAuthStore();
const router = useRouter();

const loading = ref(false);
const records = ref([]);
const total = ref(0);
const unlockedPhones = reactive({});

const stats = reactive({
  totalCount: 0,
  unassignedCount: 0,
  developingCount: 0,
  successCount: 0,
  failedCount: 0,
  highValueCount: 0
});

const filters = reactive({
  customerName: '',
  chanceSource: undefined,
  customerLevel: undefined,
  region: '',
  assignStatus: undefined,
  devStatus: undefined,
  pageNum: 1,
  pageSize: 10
});

const activePillKey = computed(() => {
  if (filters.assignStatus === 0 && filters.devStatus === undefined) return 'unassigned';
  if (filters.devStatus === 1 && filters.assignStatus === undefined) return 'developing';
  if (filters.devStatus === 2 && filters.assignStatus === undefined) return 'success';
  if (filters.devStatus === 3 && filters.assignStatus === undefined) return 'failed';
  if (filters.assignStatus === undefined && filters.devStatus === undefined) return 'all';
  return 'custom';
});

const statPills = computed(() => [
  { key: 'all', label: '全部商机', count: stats.totalCount, tone: 'navy', assignStatus: undefined, devStatus: undefined },
  { key: 'unassigned', label: '待指派', count: stats.unassignedCount, tone: 'amber', assignStatus: 0, devStatus: undefined },
  { key: 'developing', label: '跟进开发中', count: stats.developingCount, tone: 'blue', assignStatus: undefined, devStatus: 1 },
  { key: 'success', label: '开发成功转正', count: stats.successCount, tone: 'green', assignStatus: undefined, devStatus: 2 },
  { key: 'failed', label: '开发失败归档', count: stats.failedCount, tone: 'slate', assignStatus: undefined, devStatus: 3 }
]);

const regionAutoOptions = BANK_REGION_OPTIONS.map((value) => ({ value }));

const columns = [
  { title: '潜在客户与商机概要', key: 'customerInfo', width: 290 },
  { title: '客群等级 / 渠道地区', key: 'levelAndRegion', width: 190 },
  { title: '对接人与脱敏电话', key: 'contact', width: 175 },
  { title: '成功几率', key: 'successRate', width: 145 },
  { title: '派单与跟进状态', key: 'statusAndOwner', width: 230 },
  { title: '操作', key: 'actions', fixed: 'right', width: 190 }
];

const paginationConfig = computed(() => ({
  current: filters.pageNum,
  pageSize: filters.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (t) => `共 ${t} 条营销商机`
}));

// 新增/编辑表单状态
const formModalOpen = ref(false);
const saving = ref(false);
const editingId = ref(null);
const formRef = ref();
const chanceForm = reactive({
  customerName: '',
  chanceSource: '网点到访',
  contactName: '',
  phone: '',
  summary: '',
  customerLevel: '重点开发客户',
  region: '华东-上海',
  successRate: 60,
  description: '',
  version: null
});

const collisionInfo = reactive({
  hasCollision: false,
  warnings: []
});

const formRules = {
  customerName: [{ required: true, message: '请输入潜在客户名称', trigger: 'blur' }],
  chanceSource: [{ required: true, message: '请选择机会来源', trigger: 'change' }],
  phone: [
    { required: true, message: '请输入联系电话', trigger: 'blur' },
    { pattern: /^[0-9+\-()\s]{7,20}$/, message: '电话格式应为7~20位数字或区号', trigger: 'blur' }
  ],
  region: [{ required: true, message: '请输入或选择所在地区', trigger: 'change' }],
  customerLevel: [{ required: true, message: '请选择拟定客户等级', trigger: 'change' }],
  summary: [{ required: true, message: '请填写商机业务概要', trigger: 'blur' }]
};

// 指派弹窗状态
const assignModalOpen = ref(false);
const assignSaving = ref(false);
const managersLoading = ref(false);
const managerOptions = ref([]);
const assignTarget = ref(null);
const assignForm = reactive({
  assigneeId: undefined,
  version: 0
});

function levelColor(level) {
  return LEVEL_TAG_META[level]?.color || 'default';
}

function devMeta(status) {
  return DEV_STATUS_META[status] || DEV_STATUS_META[0];
}

function isArchived(record) {
  return record.devStatus === 2 || record.devStatus === 3;
}

function rateStrokeColor(rate) {
  if (rate >= 75) return '#10b981';
  if (rate >= 50) return '#1449a8';
  return '#d97706';
}

function formatDateTime(val) {
  return val ? dayjs(val).format('YYYY-MM-DD HH:mm') : '-';
}

async function fetchList() {
  loading.value = true;
  try {
    const res = await marketingApi.pageChances({
      customerName: filters.customerName || undefined,
      chanceSource: filters.chanceSource,
      customerLevel: filters.customerLevel,
      region: filters.region || undefined,
      assignStatus: filters.assignStatus,
      devStatus: filters.devStatus,
      pageNum: filters.pageNum,
      pageSize: filters.pageSize
    });
    records.value = res.records || [];
    total.value = res.total || 0;
  } finally {
    loading.value = false;
  }
}

async function fetchStats() {
  try {
    const data = await marketingApi.fetchChanceStats();
    Object.assign(stats, data);
  } catch {
    // 统计加载失败不阻塞列表主流程
  }
}

async function reloadAll() {
  await Promise.all([fetchList(), fetchStats()]);
}

function selectStatPill(pill) {
  filters.assignStatus = pill.assignStatus;
  filters.devStatus = pill.devStatus;
  filters.pageNum = 1;
  fetchList();
}

function handleSearch() {
  filters.pageNum = 1;
  fetchList();
}

function resetFilters() {
  filters.customerName = '';
  filters.chanceSource = undefined;
  filters.customerLevel = undefined;
  filters.region = '';
  filters.assignStatus = undefined;
  filters.devStatus = undefined;
  filters.pageNum = 1;
  fetchList();
}

function onTableChange(pag) {
  filters.pageNum = pag.current;
  filters.pageSize = pag.pageSize;
  fetchList();
}

async function togglePlainPhone(record) {
  if (unlockedPhones[record.id]) {
    delete unlockedPhones[record.id];
    return;
  }
  const detail = await marketingApi.getChanceDetail(record.id);
  unlockedPhones[record.id] = detail.phone || record.maskedPhone;
}

function resetChanceForm() {
  editingId.value = null;
  Object.assign(chanceForm, {
    customerName: '',
    chanceSource: '网点到访',
    contactName: '',
    phone: '',
    summary: '',
    customerLevel: '重点开发客户',
    region: '华东-上海',
    successRate: 60,
    description: '',
    version: null
  });
  collisionInfo.hasCollision = false;
  collisionInfo.warnings = [];
}

function openCreateModal() {
  resetChanceForm();
  formModalOpen.value = true;
}

async function openEditModal(record) {
  resetChanceForm();
  const detail = await marketingApi.getChanceDetail(record.id);
  editingId.value = detail.id;
  Object.assign(chanceForm, {
    customerName: detail.customerName,
    chanceSource: detail.chanceSource,
    contactName: detail.contactName || '',
    phone: detail.phone || '',
    summary: detail.summary,
    customerLevel: detail.customerLevel,
    region: detail.region,
    successRate: detail.successRate ?? 50,
    description: detail.description || '',
    version: detail.version
  });
  formModalOpen.value = true;
}

async function triggerCollisionCheck() {
  const name = chanceForm.customerName?.trim();
  const phone = chanceForm.phone?.trim();
  if (!name && !phone) {
    collisionInfo.hasCollision = false;
    collisionInfo.warnings = [];
    return;
  }
  try {
    const res = await marketingApi.detectCollision({
      customerName: name || undefined,
      phone: phone || undefined,
      excludeId: editingId.value || undefined
    });
    collisionInfo.hasCollision = Boolean(res.hasCollision);
    collisionInfo.warnings = res.warnings || [];
  } catch {
    collisionInfo.hasCollision = false;
  }
}

async function submitChanceForm() {
  try {
    await formRef.value.validate();
  } catch {
    return;
  }
  saving.value = true;
  try {
    const payload = { ...chanceForm };
    if (editingId.value) {
      await marketingApi.updateChance(editingId.value, payload);
      delete unlockedPhones[editingId.value];
      message.success('营销商机信息已更新');
    } else {
      await marketingApi.createChance(payload);
      message.success('新营销商机已成功录入');
    }
    formModalOpen.value = false;
    await reloadAll();
  } finally {
    saving.value = false;
  }
}

async function handleDelete(record) {
  await marketingApi.deleteChance(record.id);
  message.success('已删除未指派商机');
  await reloadAll();
}

async function ensureManagersLoaded() {
  if (managerOptions.value.length > 0) return;
  managersLoading.value = true;
  try {
    const list = await marketingApi.listAssignableManagers();
    managerOptions.value = Array.isArray(list) ? list : [];
  } finally {
    managersLoading.value = false;
  }
}

async function openAssignModal(record) {
  const fresh = await marketingApi.getChanceDetail(record.id);
  assignTarget.value = fresh;
  assignForm.assigneeId = fresh.assigneeId || undefined;
  assignForm.version = fresh.version ?? 0;
  assignModalOpen.value = true;
  await ensureManagersLoaded();
}

async function submitAssign() {
  if (!assignForm.assigneeId) {
    message.warning('请选择指派的目标客户经理');
    return;
  }
  assignSaving.value = true;
  try {
    await marketingApi.assignChance(assignTarget.value.id, {
      assigneeId: assignForm.assigneeId,
      version: assignForm.version
    });
    message.success('商机指派成功，已进入客户开发计划跟进池');
    assignModalOpen.value = false;
    await reloadAll();
  } catch (err) {
    if (err?.response?.status === 409) {
      const latest = await marketingApi.getChanceDetail(assignTarget.value.id);
      assignTarget.value = latest;
      assignForm.version = latest.version ?? 0;
      assignForm.assigneeId = latest.assigneeId || assignForm.assigneeId;
      await reloadAll();
    }
  } finally {
    assignSaving.value = false;
  }
}

function goDevPlan(record) {
  router.push({ path: '/marketing/plans', query: { chanceId: record.id } });
}

function goCustomerPage(customerNo) {
  router.push({ path: '/customer/list', query: { customerNo } });
}

onMounted(() => {
  reloadAll();
});
</script>

<style scoped>
.marketing-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.stat-pills-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.stat-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 7px 14px;
  background: #ffffff;
  border: 1px solid var(--bank-border);
  border-radius: 999px;
  cursor: pointer;
  transition: all 0.18s ease;
  user-select: none;
}

.stat-pill:hover {
  border-color: var(--bank-primary);
  transform: translateY(-1px);
}

.stat-pill.active {
  background: var(--bank-navy);
  border-color: var(--bank-navy);
  color: #ffffff;
  box-shadow: 0 4px 12px rgba(11, 31, 58, 0.16);
}

.pill-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #64748b;
}

.tone-navy .pill-dot { background: #1449a8; }
.tone-amber .pill-dot { background: #d97706; }
.tone-blue .pill-dot { background: #2563eb; }
.tone-green .pill-dot { background: #10b981; }
.tone-slate .pill-dot { background: #94a3b8; }

.stat-pill.active .pill-dot {
  background: var(--bank-gold);
}

.pill-label {
  font-size: 13px;
  font-weight: 500;
}

.pill-count {
  font-size: 13px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  padding: 1px 7px;
  border-radius: 999px;
  background: rgba(20, 73, 168, 0.08);
  color: var(--bank-primary);
}

.stat-pill.active .pill-count {
  background: rgba(200, 155, 60, 0.24);
  color: #f8dfa5;
}

.high-value-tip {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: #8a6116;
  background: linear-gradient(90deg, #fdf8ec, #fbf2dc);
  border: 1px solid #ecd9a8;
  padding: 6px 13px;
  border-radius: 999px;
}

.section-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.section-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--bank-text-main);
}

.section-sub {
  font-size: 12.5px;
  color: var(--bank-text-sub);
  margin-top: 3px;
}

.filter-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  margin-bottom: 16px;
  background: #f8fafd;
  border: 1px solid var(--bank-border);
  border-radius: 10px;
}

.cust-cell {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.cust-name-row {
  display: flex;
  align-items: center;
  gap: 6px;
}

.cust-name {
  font-weight: 600;
  color: var(--bank-text-main);
}

.vip-chip {
  font-size: 11px;
  font-weight: 600;
  color: #8a6116;
  background: #fdf4dc;
  border: 1px solid #ebd39a;
  padding: 0 6px;
  border-radius: 4px;
}

.chance-summary {
  font-size: 12.5px;
  color: var(--bank-text-sub);
  line-height: 1.4;
}

.converted-row {
  margin-top: 2px;
}

.mono-tag {
  cursor: pointer;
  font-variant-numeric: tabular-nums;
}

.meta-stack {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.sub-line {
  font-size: 12px;
  color: var(--bank-text-sub);
}

.contact-person {
  font-weight: 500;
  font-size: 13px;
}

.phone-line {
  display: flex;
  align-items: center;
  gap: 2px;
}

.mono-num {
  font-variant-numeric: tabular-nums;
  font-size: 12.5px;
  color: var(--bank-text-sub);
}

.eye-btn {
  padding: 0 4px;
  height: 20px;
}

.rate-box {
  padding-right: 8px;
  font-variant-numeric: tabular-nums;
}

.status-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.archived-hint {
  font-size: 12px;
  color: var(--bank-text-sub);
  border-bottom: 1px dashed #94a3b8;
  cursor: help;
}

.collision-alert {
  margin-bottom: 14px;
}

.collision-list {
  margin: 4px 0 0;
  padding-left: 18px;
  font-size: 12.5px;
}

.slider-input-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.flex-slider {
  flex: 1;
}

.assign-summary-box {
  background: #f6f9fe;
  border: 1px solid #dbe6f7;
  border-radius: 10px;
  padding: 12px 14px;
}

.assign-cust {
  font-size: 15px;
  font-weight: 600;
  color: var(--bank-navy);
}

.assign-desc {
  font-size: 12.5px;
  color: var(--bank-text-sub);
  margin: 4px 0 8px;
}

.assign-tags {
  display: flex;
  align-items: center;
  gap: 6px;
}

.version-badge {
  margin-left: auto;
  font-size: 11.5px;
  font-variant-numeric: tabular-nums;
  color: #475569;
  background: #e2e8f0;
  padding: 2px 8px;
  border-radius: 999px;
}

.mgr-option {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.mgr-name {
  font-weight: 600;
}

.mgr-meta {
  font-size: 12px;
  color: var(--bank-text-sub);
}

.assign-tip {
  font-size: 12px;
  color: var(--bank-text-sub);
  line-height: 1.5;
}
</style>
