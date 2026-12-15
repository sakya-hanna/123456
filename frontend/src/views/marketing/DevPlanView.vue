<template>
  <div class="dev-plan-page">
    <div class="page-card">
      <!-- 顶部页头与状态快筛 -->
      <div class="header-row">
        <div>
          <div class="section-title">客户开发计划与转正工作台</div>
          <div class="section-sub">
            面向已指派商机记录多轮拜访与方案推进效果，达成合作意向后一键事务转正生成正式银行客户档案
          </div>
        </div>
        <a-radio-group v-model:value="quickStatus" button-style="solid" @change="onQuickStatusChange">
          <a-radio-button value="ALL">全部已派单</a-radio-button>
          <a-radio-button :value="1">跟进开发中</a-radio-button>
          <a-radio-button :value="2">已转正建档</a-radio-button>
          <a-radio-button :value="3">失败已归档</a-radio-button>
        </a-radio-group>
      </div>

      <!-- 多条件筛选栏 -->
      <div class="filter-bar">
        <a-input
          v-model:value="filters.customerName"
          placeholder="客户名称检索"
          allow-clear
          style="width: 200px"
          @pressEnter="handleSearch"
        />
        <a-input
          v-model:value="filters.summary"
          placeholder="商机业务概要关键词"
          allow-clear
          style="width: 220px"
          @pressEnter="handleSearch"
        />
        <a-input
          v-model:value="filters.contactName"
          placeholder="联系人姓名"
          allow-clear
          style="width: 150px"
          @pressEnter="handleSearch"
        />
        <a-space>
          <a-button type="primary" ghost @click="handleSearch">
            <template #icon><SearchOutlined /></template>
            查询
          </a-button>
          <a-button @click="resetFilters">重置</a-button>
          <a-button @click="fetchChances" :loading="loading">
            <template #icon><ReloadOutlined /></template>
            刷新
          </a-button>
        </a-space>
      </div>

      <!-- 已指派商机列表 -->
      <a-table
        row-key="id"
        :columns="chanceColumns"
        :data-source="chances"
        :loading="loading"
        :pagination="paginationConfig"
        :scroll="{ x: 1120 }"
        size="middle"
        @change="onTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'customer'">
            <div class="cell-stack">
              <div class="name-line">
                <span class="cust-title">{{ record.customerName }}</span>
                <a-tag :color="levelColor(record.customerLevel)">{{ record.customerLevel }}</a-tag>
              </div>
              <div class="summary-text">{{ record.summary }}</div>
              <div v-if="record.convertedCustomerNo" class="converted-banner-inline">
                <span>正式客户编号：</span>
                <a class="cust-no-link" @click="jumpToCustomer(record.convertedCustomerNo)">
                  {{ record.convertedCustomerNo }} →
                </a>
              </div>
            </div>
          </template>

          <template v-else-if="column.key === 'contact'">
            <div class="cell-stack">
              <div>{{ record.contactName || '-' }}</div>
              <div class="sub-mono">{{ record.maskedPhone || '-' }} · {{ record.region }}</div>
            </div>
          </template>

          <template v-else-if="column.key === 'assignee'">
            <div class="cell-stack">
              <div><b>{{ record.assigneeName || '-' }}</b></div>
              <div class="sub-mono">派单：{{ formatDate(record.assignTime) }}</div>
            </div>
          </template>

          <template v-else-if="column.key === 'progress'">
            <div class="cell-stack">
              <div class="plan-metric">
                已执行 <b>{{ record.devPlanCount || 0 }}</b> 项计划
                <span v-if="record.latestPlanDate" class="sub-mono">（最近 {{ record.latestPlanDate }}）</span>
              </div>
              <a-progress
                :percent="record.successRate || 0"
                size="small"
                :stroke-color="record.devStatus === 2 ? '#10b981' : '#1449a8'"
              />
            </div>
          </template>

          <template v-else-if="column.key === 'devStatus'">
            <a-tag :color="devMeta(record.devStatus).color">
              {{ devMeta(record.devStatus).label }}
            </a-tag>
          </template>

          <template v-else-if="column.key === 'actions'">
            <a-space :size="6">
              <a-button
                :type="record.devStatus === 1 ? 'primary' : 'default'"
                size="small"
                :ghost="record.devStatus === 1"
                @click="openPlanDrawer(record)"
              >
                <template #icon><ScheduleOutlined /></template>
                {{ record.devStatus === 1 ? '维护计划 / 归档' : '查看跟进档案' }}
              </a-button>
              <a-button
                v-if="record.convertedCustomerNo"
                type="link"
                size="small"
                @click="jumpToCustomer(record.convertedCustomerNo)"
              >
                客户档案
              </a-button>
            </a-space>
          </template>
        </template>
      </a-table>
    </div>

    <!-- 右侧客户开发计划与归档抽屉 -->
    <a-drawer
      v-model:open="drawerOpen"
      :title="activeChance ? `客户开发计划跟进台 · ${activeChance.customerName}` : '客户开发计划'"
      width="780"
      destroy-on-close
    >
      <template v-if="activeChance">
        <!-- 顶部商机摘要与归档操作横幅 -->
        <div class="drawer-hero">
          <div class="hero-top">
            <div>
              <div class="hero-title-row">
                <span class="hero-cust">{{ activeChance.customerName }}</span>
                <a-tag :color="levelColor(activeChance.customerLevel)">{{ activeChance.customerLevel }}</a-tag>
                <a-tag :color="devMeta(activeChance.devStatus).color">
                  {{ devMeta(activeChance.devStatus).label }}
                </a-tag>
              </div>
              <div class="hero-summary">{{ activeChance.summary }}</div>
              <div class="hero-meta">
                <span>
                  对接人：{{ activeChance.contactName || '-' }}（{{
                    revealDrawerPhone && activeChance.phone
                      ? activeChance.phone
                      : activeChance.maskedPhone || '-'
                  }}）
                  <a-button
                    v-if="auth.hasPerm('customer:phone:plain') && activeChance.phone"
                    type="link"
                    size="small"
                    style="padding: 0 4px; height: auto"
                    :title="revealDrawerPhone ? '隐藏号码' : '查看明文号码'"
                    @click="revealDrawerPhone = !revealDrawerPhone"
                  >
                    <EyeInvisibleOutlined v-if="revealDrawerPhone" />
                    <EyeOutlined v-else />
                  </a-button>
                </span>
                <span>地区：{{ activeChance.region }}</span>
                <span>负责经理：{{ activeChance.assigneeName }}</span>
                <span>预计成功率：{{ activeChance.successRate }}%</span>
              </div>
            </div>

            <!-- 开发中状态展示「开发成功 / 开发失败」归档入口 -->
            <div v-if="activeChance.devStatus === 1" class="archive-actions">
              <a-button type="primary" class="btn-success-archive" @click="openArchiveModal('DEV_SUCCESS')">
                <template #icon><CheckCircleOutlined /></template>
                开发成功（自动转正建档）
              </a-button>
              <a-button danger ghost @click="openArchiveModal('DEV_FAILED')">
                <template #icon><CloseCircleOutlined /></template>
                开发失败
              </a-button>
            </div>
          </div>

          <!-- 已开发成功转正横幅：展示正式客户编号与跳转入口 -->
          <div v-if="activeChance.devStatus === 2" class="converted-result-box">
            <div class="converted-left">
              <CheckCircleFilled class="converted-icon" />
              <div>
                <div class="converted-headline">
                  已完成商机转正建档 · 正式银行客户编号：
                  <span class="converted-no">{{ activeChance.convertedCustomerNo || `#${activeChance.convertedCustomerId}` }}</span>
                </div>
                <div class="converted-remark">归档说明：{{ activeChance.archiveRemark || '自动转正建档' }}</div>
              </div>
            </div>
            <a-button
              v-if="auth.hasPerm('customer:info:manage')"
              type="primary"
              size="small"
              ghost
              @click="jumpToCustomer(activeChance.convertedCustomerNo)"
            >
              前往正式客户台账 →
            </a-button>
          </div>

          <!-- 已开发失败横幅 -->
          <div v-else-if="activeChance.devStatus === 3" class="failed-result-box">
            <div class="converted-headline">该商机已归档为「开发失败」（归档后计划记录只读封存）</div>
            <div class="converted-remark">失败原因：{{ activeChance.archiveRemark || '未填写备注' }}</div>
          </div>
        </div>

        <!-- 行内快捷新增开发计划区（仅开发中可用） -->
        <div v-if="activeChance.devStatus === 1" class="inline-add-card">
          <div class="add-card-header">
            <span class="add-card-title">新增跟进计划项</span>
            <div class="quick-tpl-row">
              <span class="tpl-hint">常用银行动作：</span>
              <a-tag
                v-for="tpl in planQuickTemplates"
                :key="tpl"
                class="tpl-chip"
                @click="applyPlanTemplate(tpl)"
              >
                + {{ tpl }}
              </a-tag>
            </div>
          </div>

          <a-row :gutter="10" style="margin-top: 10px">
            <a-col :span="6">
              <a-date-picker
                v-model:value="newPlanForm.planDate"
                value-format="YYYY-MM-DD"
                placeholder="计划日期"
                style="width: 100%"
              />
            </a-col>
            <a-col :span="18">
              <a-input
                v-model:value="newPlanForm.planItem"
                placeholder="填写具体开发计划项（如：联合信审经理上门核验财报并提报授信额度）"
              />
            </a-col>
          </a-row>
          <div class="add-bottom-row">
            <a-input
              v-model:value="newPlanForm.execEffect"
              placeholder="执行效果反馈（选填，也可在执行后行内补录）"
              class="flex-1"
            />
            <a-button type="primary" :loading="planAdding" @click="handleAddPlan">
              <template #icon><PlusOutlined /></template>
              添加计划
            </a-button>
          </div>
        </div>

        <!-- 视图切换栏：时间轴 / 列表 -->
        <div class="view-switch-bar">
          <span class="plan-count-title">
            跟进执行记录（共 <b>{{ plans.length }}</b> 阶段）
          </span>
          <a-radio-group v-model:value="viewMode" size="small" button-style="solid">
            <a-radio-button value="timeline">
              <FieldTimeOutlined /> 时间轴视图
            </a-radio-button>
            <a-radio-button value="table">
              <UnorderedListOutlined /> 列表视图
            </a-radio-button>
          </a-radio-group>
        </div>

        <a-spin :spinning="plansLoading">
          <a-empty v-if="plans.length === 0" description="暂无开发计划记录，请先制定首条拜访或方案推进计划" />

          <!-- 模式一：时间轴视图（支持行内编辑） -->
          <a-timeline v-else-if="viewMode === 'timeline'" class="plan-timeline">
            <a-timeline-item
              v-for="(item, index) in plans"
              :key="item.id"
              :color="item.execEffect ? 'green' : 'blue'"
            >
              <div class="timeline-card">
                <template v-if="editingPlanId === item.id">
                  <div class="inline-edit-grid">
                    <div class="edit-top-row">
                      <a-date-picker
                        v-model:value="editPlanForm.planDate"
                        value-format="YYYY-MM-DD"
                        size="small"
                        style="width: 150px"
                      />
                      <a-input
                        v-model:value="editPlanForm.planItem"
                        size="small"
                        placeholder="开发计划项内容"
                        class="flex-1"
                      />
                    </div>
                    <a-textarea
                      v-model:value="editPlanForm.execEffect"
                      :rows="2"
                      placeholder="录入客户沟通反馈与阶段执行效果..."
                    />
                    <div class="edit-btn-row">
                      <a-space>
                        <a-button type="primary" size="small" :loading="planSaving" @click="saveInlineEdit(item.id)">
                          保存修改
                        </a-button>
                        <a-button size="small" @click="cancelInlineEdit">取消</a-button>
                      </a-space>
                    </div>
                  </div>
                </template>

                <template v-else>
                  <div class="tl-head">
                    <div class="tl-date-wrap">
                      <span class="step-index">阶段 {{ index + 1 }}</span>
                      <span class="tl-date">{{ item.planDate }}</span>
                      <a-tag :color="item.execEffect ? 'success' : 'processing'">
                        {{ item.execEffect ? '已反馈效果' : '待反馈执行效果' }}
                      </a-tag>
                    </div>
                    <a-space v-if="activeChance.devStatus === 1" :size="4">
                      <a-button type="link" size="small" @click="startInlineEdit(item)">
                        {{ item.execEffect ? '编辑' : '填报效果' }}
                      </a-button>
                      <a-popconfirm
                        title="确认删除该条开发计划项？"
                        ok-text="删除"
                        cancel-text="取消"
                        @confirm="handleDeletePlan(item.id)"
                      >
                        <a-button type="link" danger size="small">删除</a-button>
                      </a-popconfirm>
                    </a-space>
                  </div>
                  <div class="tl-item-content">{{ item.planItem }}</div>
                  <div class="tl-effect-box" :class="{ empty: !item.execEffect }">
                    <span class="effect-label">执行效果：</span>
                    <span>{{ item.execEffect || '尚未录入执行反馈，点击右上角「填报效果」补充进展' }}</span>
                  </div>
                </template>
              </div>
            </a-timeline-item>
          </a-timeline>

          <!-- 模式二：列表视图（支持行内编辑） -->
          <a-table
            v-else
            row-key="id"
            :columns="planTableColumns"
            :data-source="plans"
            :pagination="false"
            size="small"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'planDate'">
                <a-date-picker
                  v-if="editingPlanId === record.id"
                  v-model:value="editPlanForm.planDate"
                  value-format="YYYY-MM-DD"
                  size="small"
                  style="width: 130px"
                />
                <span v-else class="sub-mono">{{ record.planDate }}</span>
              </template>

              <template v-else-if="column.key === 'planItem'">
                <a-textarea
                  v-if="editingPlanId === record.id"
                  v-model:value="editPlanForm.planItem"
                  :rows="2"
                  size="small"
                />
                <span v-else>{{ record.planItem }}</span>
              </template>

              <template v-else-if="column.key === 'execEffect'">
                <a-textarea
                  v-if="editingPlanId === record.id"
                  v-model:value="editPlanForm.execEffect"
                  :rows="2"
                  size="small"
                  placeholder="填写执行效果"
                />
                <span v-else :class="{ 'muted-text': !record.execEffect }">
                  {{ record.execEffect || '待填报' }}
                </span>
              </template>

              <template v-else-if="column.key === 'actions'">
                <template v-if="activeChance.devStatus === 1">
                  <a-space v-if="editingPlanId === record.id" :size="4">
                    <a-button type="link" size="small" :loading="planSaving" @click="saveInlineEdit(record.id)">
                      保存
                    </a-button>
                    <a-button type="link" size="small" @click="cancelInlineEdit">取消</a-button>
                  </a-space>
                  <a-space v-else :size="4">
                    <a-button type="link" size="small" @click="startInlineEdit(record)">编辑</a-button>
                    <a-popconfirm
                      title="确认删除该条计划？"
                      ok-text="删除"
                      cancel-text="取消"
                      @confirm="handleDeletePlan(record.id)"
                    >
                      <a-button type="link" danger size="small">删除</a-button>
                    </a-popconfirm>
                  </a-space>
                </template>
                <span v-else class="muted-text">已封存</span>
              </template>
            </template>
          </a-table>
        </a-spin>
      </template>
    </a-drawer>

    <!-- 归档确认弹窗（开发成功自动转正 / 开发失败归档） -->
    <a-modal
      v-model:open="archiveModalOpen"
      :title="archiveForm.archiveResult === 'DEV_SUCCESS' ? '确认开发成功并自动转正建档' : '确认开发失败归档'"
      width="540px"
      :confirm-loading="archiving"
      :ok-text="archiveForm.archiveResult === 'DEV_SUCCESS' ? '确认转正建档' : '确认失败归档'"
      :ok-button-props="{ danger: archiveForm.archiveResult === 'DEV_FAILED' }"
      cancel-text="取消"
      @ok="submitArchive"
    >
      <a-alert
        v-if="archiveForm.archiveResult === 'DEV_SUCCESS'"
        type="success"
        show-icon
        style="margin-bottom: 14px"
        message="事务级自动转正说明"
        :description="`确认后系统将在同一数据库事务中为「${activeChance?.customerName}」自动生成唯一 BK 银行客户编号，写入正式客户档案并绑定管户经理（${activeChance?.assigneeName}），商机成功率置为 100% 且不可逆。`"
      />
      <a-alert
        v-else
        type="warning"
        show-icon
        style="margin-bottom: 14px"
        message="开发失败归档说明"
        description="归档为开发失败后，该商机下的开发计划将封存归档，请如实填写客户未达成合作的核心原因以便复盘。"
      />

      <a-form layout="vertical">
        <a-form-item v-if="archiveForm.archiveResult === 'DEV_SUCCESS'" label="转正建档客群属性">
          <a-radio-group v-model:value="archiveForm.customerType">
            <a-radio value="">按客户名称智能识别（推荐）</a-radio>
            <a-radio value="CORPORATE">对公企业客户</a-radio>
            <a-radio value="RETAIL">零售个人客户</a-radio>
          </a-radio-group>
        </a-form-item>

        <div v-if="archiveForm.archiveResult === 'DEV_FAILED'" class="fail-reason-tags">
          <span class="tpl-hint">常见原因快选：</span>
          <a-tag
            v-for="reason in failQuickReasons"
            :key="reason"
            class="tpl-chip"
            @click="archiveForm.archiveRemark = reason"
          >
            {{ reason }}
          </a-tag>
        </div>

        <a-form-item
          :label="archiveForm.archiveResult === 'DEV_SUCCESS' ? '转正建档备注（选填）' : '开发失败原因说明（必填）'"
          :required="archiveForm.archiveResult === 'DEV_FAILED'"
        >
          <a-textarea
            v-model:value="archiveForm.archiveRemark"
            :rows="3"
            :placeholder="
              archiveForm.archiveResult === 'DEV_SUCCESS'
                ? '例如：已完成授信合同面签与基本户开立，首期资金即将到位'
                : '请详细说明未达成合作原因（如利率条件、授信准入、竞行竞争等）'
            "
          />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import dayjs from 'dayjs';
import { message } from 'ant-design-vue';
import {
  CheckCircleFilled,
  CheckCircleOutlined,
  CloseCircleOutlined,
  EyeInvisibleOutlined,
  EyeOutlined,
  FieldTimeOutlined,
  PlusOutlined,
  ReloadOutlined,
  ScheduleOutlined,
  SearchOutlined,
  UnorderedListOutlined
} from '@ant-design/icons-vue';
import { useAuthStore } from '@/stores/auth';
import { DEV_STATUS_META, LEVEL_TAG_META, marketingApi } from '@/api/marketing';

const auth = useAuthStore();
const route = useRoute();
const router = useRouter();

const loading = ref(false);
const revealDrawerPhone = ref(false);
const chances = ref([]);
const total = ref(0);
const quickStatus = ref('ALL');

const filters = reactive({
  customerName: '',
  summary: '',
  contactName: '',
  devStatus: undefined,
  pageNum: 1,
  pageSize: 10
});

const chanceColumns = [
  { title: '已指派客户与商机概要', key: 'customer', width: 320 },
  { title: '联系人与地区', key: 'contact', width: 185 },
  { title: '负责经理', key: 'assignee', width: 150 },
  { title: '计划执行与转化进度', key: 'progress', width: 200 },
  { title: '当前状态', key: 'devStatus', width: 150 },
  { title: '操作', key: 'actions', fixed: 'right', width: 205 }
];

const paginationConfig = computed(() => ({
  current: filters.pageNum,
  pageSize: filters.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (t) => `共 ${t} 条已指派商机`
}));

// 抽屉与开发计划状态
const drawerOpen = ref(false);
const activeChance = ref(null);
const plansLoading = ref(false);
const plans = ref([]);
const viewMode = ref('timeline');

const planQuickTemplates = [
  '上门尽调收集财报与征信资料',
  '联合产品经理汇报定制金融方案',
  '邀约贵宾室洽谈专属利率与费率',
  '跟进合同签署与开户落地手续'
];

const failQuickReasons = [
  '竞行提供更低授信利率或费率补贴',
  '企业征信或抵押物未达本行授信准入标准',
  '客户资金安排变更，暂缓本期融资/配置计划',
  '结算系统改造周期较长，暂不更换主办行'
];

const newPlanForm = reactive({
  planDate: dayjs().format('YYYY-MM-DD'),
  planItem: '',
  execEffect: ''
});
const planAdding = ref(false);

// 行内编辑状态
const editingPlanId = ref(null);
const planSaving = ref(false);
const editPlanForm = reactive({
  planDate: '',
  planItem: '',
  execEffect: ''
});

const planTableColumns = [
  { title: '计划日期', key: 'planDate', width: 140 },
  { title: '开发计划项内容', key: 'planItem', width: 250 },
  { title: '执行效果反馈', key: 'execEffect' },
  { title: '操作', key: 'actions', width: 120 }
];

// 归档弹窗状态
const archiveModalOpen = ref(false);
const archiving = ref(false);
const archiveForm = reactive({
  archiveResult: 'DEV_SUCCESS',
  archiveRemark: '',
  customerType: ''
});

function levelColor(level) {
  return LEVEL_TAG_META[level]?.color || 'default';
}

function devMeta(status) {
  return DEV_STATUS_META[status] || DEV_STATUS_META[0];
}

function formatDate(val) {
  return val ? dayjs(val).format('YYYY-MM-DD') : '-';
}

async function fetchChances() {
  loading.value = true;
  try {
    const res = await marketingApi.pageAssignedChances({
      customerName: filters.customerName || undefined,
      summary: filters.summary || undefined,
      contactName: filters.contactName || undefined,
      devStatus: filters.devStatus,
      pageNum: filters.pageNum,
      pageSize: filters.pageSize
    });
    chances.value = res.records || [];
    total.value = res.total || 0;
  } finally {
    loading.value = false;
  }
}

function onQuickStatusChange() {
  filters.devStatus = quickStatus.value === 'ALL' ? undefined : quickStatus.value;
  filters.pageNum = 1;
  fetchChances();
}

function handleSearch() {
  filters.pageNum = 1;
  fetchChances();
}

function resetFilters() {
  filters.customerName = '';
  filters.summary = '';
  filters.contactName = '';
  quickStatus.value = 'ALL';
  filters.devStatus = undefined;
  filters.pageNum = 1;
  fetchChances();
}

function onTableChange(pag) {
  filters.pageNum = pag.current;
  filters.pageSize = pag.pageSize;
  fetchChances();
}

async function loadPlansForActiveChance() {
  if (!activeChance.value) return;
  plansLoading.value = true;
  try {
    const [freshChance, planList] = await Promise.all([
      marketingApi.getChanceDetail(activeChance.value.id),
      marketingApi.listPlans(activeChance.value.id)
    ]);
    activeChance.value = freshChance;
    plans.value = Array.isArray(planList) ? planList : [];
  } finally {
    plansLoading.value = false;
  }
}

async function openPlanDrawer(record) {
  activeChance.value = { ...record };
  revealDrawerPhone.value = false;
  editingPlanId.value = null;
  newPlanForm.planDate = dayjs().format('YYYY-MM-DD');
  newPlanForm.planItem = '';
  newPlanForm.execEffect = '';
  drawerOpen.value = true;
  await loadPlansForActiveChance();
}

function applyPlanTemplate(tpl) {
  newPlanForm.planItem = newPlanForm.planItem ? `${newPlanForm.planItem}；${tpl}` : tpl;
}

async function handleAddPlan() {
  if (!newPlanForm.planDate) {
    message.warning('请选择计划执行日期');
    return;
  }
  if (!newPlanForm.planItem.trim()) {
    message.warning('请填写开发计划具体内容');
    return;
  }
  planAdding.value = true;
  try {
    await marketingApi.createPlan({
      chanceId: activeChance.value.id,
      planDate: newPlanForm.planDate,
      planItem: newPlanForm.planItem.trim(),
      execEffect: newPlanForm.execEffect?.trim() || undefined
    });
    message.success('已新增开发计划项');
    newPlanForm.planItem = '';
    newPlanForm.execEffect = '';
    await Promise.all([loadPlansForActiveChance(), fetchChances()]);
  } finally {
    planAdding.value = false;
  }
}

function startInlineEdit(plan) {
  editingPlanId.value = plan.id;
  editPlanForm.planDate = plan.planDate;
  editPlanForm.planItem = plan.planItem;
  editPlanForm.execEffect = plan.execEffect || '';
}

function cancelInlineEdit() {
  editingPlanId.value = null;
}

async function saveInlineEdit(planId) {
  if (!editPlanForm.planDate || !editPlanForm.planItem.trim()) {
    message.warning('计划日期和内容不能为空');
    return;
  }
  planSaving.value = true;
  try {
    await marketingApi.updatePlan(planId, {
      planDate: editPlanForm.planDate,
      planItem: editPlanForm.planItem.trim(),
      execEffect: editPlanForm.execEffect?.trim() || ''
    });
    message.success('开发计划与执行效果已更新');
    editingPlanId.value = null;
    await Promise.all([loadPlansForActiveChance(), fetchChances()]);
  } finally {
    planSaving.value = false;
  }
}

async function handleDeletePlan(planId) {
  await marketingApi.deletePlan(planId);
  message.success('已删除该开发计划项');
  if (editingPlanId.value === planId) {
    editingPlanId.value = null;
  }
  await Promise.all([loadPlansForActiveChance(), fetchChances()]);
}

function openArchiveModal(resultType) {
  archiveForm.archiveResult = resultType;
  archiveForm.archiveRemark =
    resultType === 'DEV_SUCCESS' ? '达成业务合作意向并完成签约，自动转正建档' : '';
  archiveForm.customerType = '';
  archiveModalOpen.value = true;
}

async function submitArchive() {
  if (archiveForm.archiveResult === 'DEV_FAILED' && !archiveForm.archiveRemark.trim()) {
    message.warning('归档为开发失败时，请填写失败原因说明');
    return;
  }
  archiving.value = true;
  try {
    const updated = await marketingApi.archiveChance(activeChance.value.id, {
      archiveResult: archiveForm.archiveResult,
      archiveRemark: archiveForm.archiveRemark.trim() || undefined,
      customerType: archiveForm.customerType || undefined
    });
    archiveModalOpen.value = false;
    editingPlanId.value = null;
    if (archiveForm.archiveResult === 'DEV_SUCCESS') {
      message.success(`开发成功！已自动生成正式客户档案：${updated.convertedCustomerNo || ''}`);
    } else {
      message.info('已将该商机归档为开发失败');
    }
    await Promise.all([loadPlansForActiveChance(), fetchChances()]);
  } finally {
    archiving.value = false;
  }
}

function jumpToCustomer(customerNo) {
  drawerOpen.value = false;
  router.push({
    path: '/customer/list',
    query: customerNo ? { customerNo } : undefined
  });
}

onMounted(async () => {
  await fetchChances();
  const targetId = Number(route.query.chanceId);
  if (targetId) {
    try {
      const detail = await marketingApi.getChanceDetail(targetId);
      if (detail && detail.assignStatus === 1) {
        await openPlanDrawer(detail);
      }
    } catch {
      // 无权限或不存在时忽略自动打开
    }
  }
});
</script>

<style scoped>
.header-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 14px;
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

.cell-stack {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.name-line {
  display: flex;
  align-items: center;
  gap: 8px;
}

.cust-title {
  font-weight: 600;
  color: var(--bank-text-main);
}

.summary-text {
  font-size: 12.5px;
  color: var(--bank-text-sub);
}

.converted-banner-inline {
  font-size: 12px;
  color: #059669;
  font-variant-numeric: tabular-nums;
}

.cust-no-link {
  font-weight: 600;
  color: #059669;
  cursor: pointer;
}

.cust-no-link:hover {
  text-decoration: underline;
}

.sub-mono {
  font-size: 12px;
  color: var(--bank-text-sub);
  font-variant-numeric: tabular-nums;
}

.plan-metric {
  font-size: 12.5px;
}

/* 抽屉样式 */
.drawer-hero {
  background: linear-gradient(135deg, #f5f8ff 0%, #fcfdff 100%);
  border: 1px solid #dce6f7;
  border-radius: 12px;
  padding: 16px;
  margin-bottom: 16px;
}

.hero-top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  flex-wrap: wrap;
}

.hero-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.hero-cust {
  font-size: 17px;
  font-weight: 700;
  color: var(--bank-navy);
}

.hero-summary {
  font-size: 13.5px;
  color: var(--bank-text-main);
  margin: 6px 0;
}

.hero-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  font-size: 12px;
  color: var(--bank-text-sub);
}

.archive-actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

.btn-success-archive {
  background: #059669;
  border-color: #059669;
}

.btn-success-archive:hover {
  background: #047857 !important;
  border-color: #047857 !important;
}

.converted-result-box {
  margin-top: 14px;
  padding: 12px 14px;
  background: #ecfdf5;
  border: 1px solid #a7f3d0;
  border-radius: 9px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.converted-left {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.converted-icon {
  color: #059669;
  font-size: 20px;
  margin-top: 2px;
}

.converted-headline {
  font-size: 13.5px;
  font-weight: 600;
  color: #065f46;
}

.converted-no {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  background: #d1fae5;
  padding: 2px 8px;
  border-radius: 5px;
  color: #047857;
}

.converted-remark {
  font-size: 12px;
  color: #047857;
  margin-top: 2px;
}

.failed-result-box {
  margin-top: 14px;
  padding: 10px 14px;
  background: #fef2f2;
  border: 1px solid #fecaca;
  border-radius: 9px;
}

.failed-result-box .converted-headline {
  color: #991b1b;
}

.failed-result-box .converted-remark {
  color: #b91c1c;
}

.inline-add-card {
  background: #f9fbff;
  border: 1px dashed #b9ceef;
  border-radius: 10px;
  padding: 13px 15px;
  margin-bottom: 18px;
}

.add-card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
}

.add-card-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--bank-navy);
}

.quick-tpl-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
}

.tpl-hint {
  font-size: 12px;
  color: var(--bank-text-sub);
}

.tpl-chip {
  cursor: pointer;
  margin-inline-end: 0;
  font-size: 11.5px;
  background: #ffffff;
  border-color: #d6e2f5;
}

.tpl-chip:hover {
  color: var(--bank-primary);
  border-color: var(--bank-primary);
}

.add-bottom-row {
  display: flex;
  gap: 10px;
  margin-top: 10px;
}

.flex-1 {
  flex: 1;
}

.view-switch-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.plan-count-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--bank-text-main);
}

.plan-timeline {
  margin-top: 8px;
  padding-left: 4px;
}

.timeline-card {
  background: #ffffff;
  border: 1px solid var(--bank-border);
  border-radius: 10px;
  padding: 12px 14px;
  box-shadow: 0 1px 4px rgba(11, 31, 58, 0.03);
}

.tl-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.tl-date-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
}

.step-index {
  font-size: 11.5px;
  font-weight: 700;
  color: var(--bank-navy);
  background: #eaeff8;
  padding: 2px 8px;
  border-radius: 999px;
}

.tl-date {
  font-size: 13px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--bank-text-main);
}

.tl-item-content {
  font-size: 13.5px;
  color: var(--bank-text-main);
  line-height: 1.5;
  margin-bottom: 8px;
}

.tl-effect-box {
  font-size: 12.5px;
  background: #f0fdf4;
  border: 1px solid #bbf7d0;
  color: #166534;
  padding: 8px 10px;
  border-radius: 7px;
}

.tl-effect-box.empty {
  background: #f8fafc;
  border-color: #e2e8f0;
  color: #64748b;
}

.effect-label {
  font-weight: 600;
}

.inline-edit-grid {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.edit-top-row {
  display: flex;
  gap: 8px;
}

.edit-btn-row {
  display: flex;
  justify-content: flex-end;
}

.muted-text {
  color: #94a3b8;
  font-size: 12px;
}

.fail-reason-tags {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-bottom: 12px;
}
</style>
