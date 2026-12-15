<template>
  <div class="churn-page">
    <!-- 顶部状态统计卡片（支持点击快捷筛选） -->
    <div class="stats-grid">
      <div
        class="stat-card clickable"
        :class="{ active: query.status === 0 }"
        @click="quickFilterStatus(0)"
      >
        <div class="stat-top">
          <span class="stat-label">预警中 · 待首次介入</span>
          <WarningOutlined class="stat-icon warn" />
        </div>
        <div class="stat-num warn-text tabular-nums">{{ stats.warningCount }} <span class="unit">户</span></div>
        <div class="stat-foot">超 {{ stats.thresholdDays || 180 }} 天无交易，急需回访触达</div>
      </div>

      <div
        class="stat-card clickable"
        :class="{ active: query.status === 1 }"
        @click="quickFilterStatus(1)"
      >
        <div class="stat-top">
          <span class="stat-label">暂缓流失 · 挽留跟进中</span>
          <ClockCircleOutlined class="stat-icon info" />
        </div>
        <div class="stat-num info-text tabular-nums">{{ stats.reprievingCount }} <span class="unit">户</span></div>
        <div class="stat-foot">已启动挽留措施，持续跟踪资金回流</div>
      </div>

      <div class="stat-card">
        <div class="stat-top">
          <span class="stat-label">在途预警风险敞口 AUM</span>
          <SafetyCertificateOutlined class="stat-icon gold" />
        </div>
        <div class="stat-num gold-text tabular-nums">{{ formatWanYuan(stats.atRiskAum) }}</div>
        <div class="stat-foot tabular-nums">精确敞口：{{ formatCurrency(stats.atRiskAum) }}</div>
      </div>

      <div
        class="stat-card clickable"
        :class="{ active: query.status === 3 || query.status === 2 }"
        @click="quickFilterStatus(query.status === 3 ? 2 : 3)"
      >
        <div class="stat-top">
          <span class="stat-label">已挽回 / 已确认流失</span>
          <CheckCircleOutlined class="stat-icon ok" />
        </div>
        <div class="stat-num tabular-nums">
          <span class="ok-text">{{ stats.recoveredCount }}</span>
          <span class="slash">/</span>
          <span class="danger-text">{{ stats.confirmedCount }}</span>
          <span class="unit">户</span>
        </div>
        <div class="stat-foot">闭环挽回率：{{ recoveryRateText }}（点击切换查看）</div>
      </div>
    </div>

    <!-- 预警检测提示条与主表格 -->
    <div class="page-card">
      <div class="scan-banner">
        <div class="scan-banner-left">
          <div class="scan-badge">双通道反流失预警引擎</div>
          <div class="scan-text">
            系统每日凌晨 <strong>02:00</strong> 自动扫描全行超过 <strong>{{ stats.thresholdDays || 180 }} 天</strong> 未发生新金融交易的正常客户；
            <template v-if="auth.isAllScope">
              管理员与销售经理可随时手动触发全行幂等检测。
            </template>
            <template v-else>
              当前为客户经理管户隔离视角，仅展示您名下需跟进的预警与流失记录。
            </template>
          </div>
        </div>
        <a-space>
          <a-button @click="refreshAll">
            <template #icon><ReloadOutlined /></template>
            刷新
          </a-button>
          <a-button
            v-if="auth.isAllScope"
            type="primary"
            :loading="scanning"
            class="scan-btn"
            @click="handleManualScan"
          >
            <template #icon><ThunderboltOutlined /></template>
            立即检测流失预警
          </a-button>
        </a-space>
      </div>

      <!-- 多条件筛选栏 -->
      <div class="filter-bar">
        <a-form layout="inline" :model="query" class="filter-form" @finish="handleSearch">
          <a-form-item label="客户名称 / 编号">
            <a-input
              v-model:value="query.customerName"
              placeholder="输入客户名称或 BK 编号"
              allow-clear
              style="width: 195px"
              @pressEnter="handleSearch"
            />
          </a-form-item>
          <a-form-item v-if="auth.isAllScope" label="管户客户经理">
            <a-input
              v-model:value="query.managerName"
              placeholder="如 王芳 / 陈浩"
              allow-clear
              style="width: 150px"
              @pressEnter="handleSearch"
            />
          </a-form-item>
          <a-form-item label="流失状态">
            <a-select
              v-model:value="query.status"
              placeholder="全部状态"
              allow-clear
              style="width: 145px"
            >
              <a-select-option :value="0">预警中（待介入）</a-select-option>
              <a-select-option :value="1">暂缓流失（跟进中）</a-select-option>
              <a-select-option :value="2">确认流失（已归档）</a-select-option>
              <a-select-option :value="3">已挽回（恢复正常）</a-select-option>
            </a-select>
          </a-form-item>
          <a-form-item>
            <a-space>
              <a-button type="primary" html-type="submit">
                <template #icon><SearchOutlined /></template>
                查询
              </a-button>
              <a-button @click="handleReset">重置</a-button>
            </a-space>
          </a-form-item>
        </a-form>
      </div>

      <!-- 客户流失预警与挽留台账表 -->
      <a-table
        row-key="id"
        :columns="columns"
        :data-source="records"
        :loading="loading"
        :pagination="{
          current: pagination.pageNum,
          pageSize: pagination.pageSize,
          total: pagination.total,
          showSizeChanger: true,
          showTotal: (t) => `共 ${t} 条流失管理记录`
        }"
        :scroll="{ x: 930 }"
        size="middle"
        @change="handleTableChange"
      >
        <template #bodyCell="{ column, record }">
          <!-- 客户名称、编号与客群等级 -->
          <template v-if="column.key === 'customerInfo'">
            <div class="cust-cell">
              <div class="cust-top">
                <a class="cust-link" @click="openReprieveDrawer(record)">{{ record.customerName }}</a>
                <span v-if="record.customerLevel" class="level-pill" :class="levelClass(record.customerLevel)">
                  {{ record.customerLevel }}
                </span>
              </div>
              <div class="cust-sub">
                <span class="code-text">{{ record.customerNo }}</span>
                <span v-if="record.region" class="sep">· {{ record.region }}</span>
              </div>
            </div>
          </template>

          <!-- 涉及 AUM 规模 -->
          <template v-else-if="column.key === 'aumBalance'">
            <div class="aum-cell tabular-nums">
              <div class="aum-main">{{ formatCurrency(record.aumBalance) }}</div>
              <div class="aum-sub">{{ formatWanYuan(record.aumBalance) }}</div>
            </div>
          </template>

          <!-- 管户经理 -->
          <template v-else-if="column.key === 'managerName'">
            <span class="mgr-badge">
              <UserOutlined /> {{ record.managerName }}
            </span>
          </template>

          <!-- 前次下单时间与高危/极危风险天数标签 -->
          <template v-else-if="column.key === 'riskDays'">
            <div class="risk-cell">
              <div class="risk-tag-row">
                <span v-if="record.inactiveDays > 240" class="risk-pill critical tabular-nums">
                  <FireOutlined /> 极危 · {{ record.inactiveDays }} 天未交易
                </span>
                <span v-else-if="record.inactiveDays > 180" class="risk-pill high tabular-nums">
                  <WarningOutlined /> 高危 · {{ record.inactiveDays }} 天未交易
                </span>
                <span v-else class="risk-pill normal tabular-nums">
                  {{ record.inactiveDays ?? 0 }} 天未交易
                </span>
              </div>
              <div class="last-order-sub tabular-nums">
                前次交易：{{ formatDate(record.lastOrderTime) || '建档后未交易' }}
              </div>
            </div>
          </template>

          <!-- 暂缓措施跟进次数 -->
          <template v-else-if="column.key === 'reprieveCount'">
            <a-tag :color="record.reprieveCount > 0 ? 'processing' : 'default'" class="tabular-nums">
              已执行 {{ record.reprieveCount || 0 }} 次措施
            </a-tag>
          </template>

          <!-- 流失状态与时间节点 -->
          <template v-else-if="column.key === 'status'">
            <div class="status-cell">
              <a-tag :color="churnStatusColor(record.status)" class="status-tag">
                {{ churnStatusLabel(record.status) }}
              </a-tag>
              <div class="time-sub tabular-nums">
                <template v-if="record.status === 2 && record.confirmLossTime">
                  流失于 {{ formatDate(record.confirmLossTime) }}
                </template>
                <template v-else>
                  预警于 {{ formatDate(record.warningTime) }}
                </template>
              </div>
            </div>
          </template>

          <!-- 操作列 -->
          <template v-else-if="column.key === 'action'">
            <a-space :size="6" wrap>
              <template v-if="record.status === 0 || record.status === 1">
                <a-button
                  v-if="auth.hasPerm('churn:manage:reprieve')"
                  type="primary"
                  size="small"
                  ghost
                  @click="openReprieveDrawer(record)"
                >
                  暂缓流失
                </a-button>
                <a-button
                  v-if="auth.hasPerm('churn:manage:confirm')"
                  danger
                  size="small"
                  @click="openConfirmLossModal(record)"
                >
                  确认流失
                </a-button>
              </template>
              <template v-else>
                <a-button type="link" size="small" @click="openReprieveDrawer(record)">
                  挽留记录
                </a-button>
              </template>
            </a-space>
          </template>
        </template>
      </a-table>
    </div>

    <!-- 一键扫描检测结果反馈弹窗 -->
    <a-modal
      v-model:open="scanModalOpen"
      title="客户流失预警扫描完成"
      :footer="null"
      width="500px"
    >
      <div v-if="lastScanResult" class="scan-result-box">
        <div class="scan-count-circle" :class="lastScanResult.scannedCount > 0 ? 'has-new' : 'zero-new'">
          <div class="num tabular-nums">{{ lastScanResult.scannedCount }}</div>
          <div class="lbl">新增预警户数</div>
        </div>
        <div class="scan-meta">
          检测阈值：连续 <strong>{{ lastScanResult.thresholdDays || 180 }}</strong> 天无金融业务交易 · 检测时间：{{ lastScanResult.scanTime }}
        </div>
        <template v-if="lastScanResult.scannedCount > 0">
          <div class="new-names-box">
            <div class="names-title">本次新纳入流失预警池的客户名单：</div>
            <div class="names-tags">
              <a-tag
                v-for="name in lastScanResult.newCustomerNames"
                :key="name"
                color="warning"
              >
                {{ name }}
              </a-tag>
            </div>
          </div>
        </template>
        <template v-else>
          <a-alert
            type="success"
            show-icon
            message="全行存量正常客户交易活跃度良好，本次未发现新的超期未交易客户（已处于预警/暂缓中的客户自动幂等跳过）。"
          />
        </template>
        <div class="scan-modal-footer">
          <a-button type="primary" @click="scanModalOpen = false">我知道了</a-button>
        </div>
      </div>
    </a-modal>

    <!-- 右侧「暂缓流失挽留抽屉」 -->
    <a-drawer
      v-model:open="drawerOpen"
      :title="activeChurn ? `${activeChurn.customerName} · 暂缓流失与客户挽留工作台` : '客户挽留工作台'"
      width="620"
      destroy-on-close
    >
      <template v-if="activeChurn">
        <!-- 客户风险画像头卡 -->
        <div class="churn-hero">
          <div class="churn-hero-main">
            <div class="churn-hero-title">
              <span class="c-name">{{ activeChurn.customerName }}</span>
              <span v-if="activeChurn.customerLevel" class="level-pill" :class="levelClass(activeChurn.customerLevel)">
                {{ activeChurn.customerLevel }}
              </span>
              <a-tag :color="churnStatusColor(activeChurn.status)">
                {{ churnStatusLabel(activeChurn.status) }}
              </a-tag>
            </div>
            <div class="churn-hero-meta">
              编号：<span class="code-text">{{ activeChurn.customerNo }}</span>
              <span class="sep">·</span>
              管户经理：<strong>{{ activeChurn.managerName }}</strong>
              <span class="sep">·</span>
              前次下单：<span class="tabular-nums">{{ activeChurn.lastOrderTime || '未曾下单' }}</span>
            </div>
          </div>
          <div class="churn-hero-side">
            <div class="side-lbl">涉及 AUM 资产 / 停滞天数</div>
            <div class="side-aum tabular-nums">{{ formatWanYuan(activeChurn.aumBalance) }}</div>
            <div class="side-days tabular-nums">已连续 {{ activeChurn.inactiveDays }} 天无交易</div>
          </div>
        </div>

        <!-- 已确认流失原因展示 -->
        <a-alert
          v-if="activeChurn.status === 2"
          type="error"
          show-icon
          class="mb-16"
          :message="`已于 ${activeChurn.confirmLossTime || ''} 确认流失归档`"
          :description="`归档流失原因：${activeChurn.lossReason || '未记录'}`"
        />

        <!-- 已挽回成功展示 -->
        <a-alert
          v-else-if="activeChurn.status === 3"
          type="success"
          show-icon
          class="mb-16"
          message="该客户已完成挽留闭环，正式客户档案已恢复为【正常】状态"
        />

        <!-- 未闭环（预警中 / 暂缓流失）挽留操作面板 -->
        <div
          v-if="(activeChurn.status === 0 || activeChurn.status === 1) && auth.hasPerm('churn:manage:reprieve')"
          class="reprieve-action-card"
        >
          <div class="reprieve-card-head">
            <div class="head-title">录入新一轮暂缓挽留措施</div>
            <a-popconfirm
              title="确认客户已同意留存或恢复业务往来？确认后将解除流失预警并恢复正式客户为【正常】状态。"
              ok-text="确认挽留成功"
              cancel-text="取消"
              @confirm="handleRecoverSuccess"
            >
              <a-button type="primary" class="recover-btn" :loading="recovering">
                <template #icon><CheckCircleOutlined /></template>
                挽留成功（恢复正常客户）
              </a-button>
            </a-popconfirm>
          </div>

          <!-- 内置银行快捷挽留措施模板标签 -->
          <div class="template-bar">
            <div class="tpl-label">快捷银行挽留策略模板（点击一键填入）：</div>
            <div class="tpl-tags">
              <a-tag
                v-for="tpl in REPRIEVE_TEMPLATES"
                :key="tpl.tag"
                class="tpl-chip"
                @click="applyReprieveTemplate(tpl)"
              >
                + {{ tpl.tag }}
              </a-tag>
            </div>
          </div>

          <a-form layout="vertical" :model="reprieveForm">
            <a-form-item label="暂缓/挽留具体执行措施" required>
              <a-textarea
                v-model:value="reprieveForm.measureContent"
                :rows="3"
                :maxlength="500"
                show-count
                placeholder="请详述电话回访、上门面谈、专享利率/费率优惠申请或贵宾权益配置方案..."
              />
            </a-form-item>
            <a-form-item label="客户沟通反馈与下步跟进约定">
              <a-textarea
                v-model:value="reprieveForm.resultFeedback"
                :rows="2"
                :maxlength="500"
                placeholder="例如：客户认可专享大额存单收益，约本周五上午到网点办理续存签约"
              />
            </a-form-item>
            <div class="reprieve-submit-row">
              <span class="flow-hint">
                {{ activeChurn.status === 0 ? '提示：提交首条措施后，状态将自动由【预警中】流转为【暂缓流失】' : '提示：可分阶段持续追加多轮跟进记录' }}
              </span>
              <a-button
                type="primary"
                :loading="reprieveSubmitting"
                @click="submitReprieve"
              >
                提交暂缓挽留措施
              </a-button>
            </div>
          </a-form>
        </div>

        <!-- 历史挽留措施时间轴 -->
        <div class="timeline-section">
          <div class="timeline-header">
            <span><HistoryOutlined /> 历史暂缓挽留措施时间轴（{{ reprieves.length }}）</span>
          </div>
          <a-spin :spinning="reprievesLoading">
            <a-empty
              v-if="reprieves.length === 0"
              description="暂未录入挽留措施，请尽快启动首次客户回访"
              class="py-20"
            />
            <a-timeline v-else class="reprieve-timeline">
              <a-timeline-item
                v-for="(item, idx) in reprieves"
                :key="item.id"
                :color="idx === 0 ? 'blue' : 'gray'"
              >
                <div class="tl-card">
                  <div class="tl-meta">
                    <span class="tl-time tabular-nums">{{ item.createdAt }}</span>
                    <a-tag color="blue" class="compact-tag">执行人：{{ item.operatorName }}</a-tag>
                  </div>
                  <div class="tl-measure">{{ item.measureContent }}</div>
                  <div v-if="item.resultFeedback" class="tl-feedback">
                    <span class="fb-label">客户反馈：</span>{{ item.resultFeedback }}
                  </div>
                </div>
              </a-timeline-item>
            </a-timeline>
          </a-spin>
        </div>
      </template>
    </a-drawer>

    <!-- 「确认流失」归档弹窗 -->
    <a-modal
      v-model:open="confirmModalOpen"
      title="确认客户流失归档"
      width="540px"
      ok-text="确认流失并归档"
      :ok-button-props="{ danger: true }"
      :confirm-loading="confirmSubmitting"
      destroy-on-close
      @ok="submitConfirmLoss"
    >
      <div v-if="confirmTarget">
        <a-alert
          type="warning"
          show-icon
          class="mb-16"
          :message="`确认将「${confirmTarget.customerName}」(${confirmTarget.customerNo}) 标记为正式流失？`"
          description="确认后该流失记录归档为【确认流失】，正式客户档案将同步变更为【已流失】，操作全程记入合规审计日志。"
        />

        <div class="reason-presets">
          <div class="preset-label">常见银行客户流失原因（点击快捷选用，可多选组合并补充）：</div>
          <div class="preset-list">
            <a-tag
              v-for="reason in LOSS_REASON_TEMPLATES"
              :key="reason"
              class="reason-chip"
              @click="appendLossReason(reason)"
            >
              + {{ reason }}
            </a-tag>
          </div>
        </div>

        <a-form layout="vertical" :model="confirmForm">
          <a-form-item label="客户流失原因详述与复盘分析" required>
            <a-textarea
              v-model:value="confirmForm.lossReason"
              :rows="4"
              :maxlength="500"
              show-count
              placeholder="请如实填报竞争对手政策对比、资金去向或服务痛点分析，以便支行后续改进产品定价与服务流程..."
            />
          </a-form-item>
        </a-form>
      </div>
    </a-modal>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { useRoute } from 'vue-router';
import { message } from 'ant-design-vue';
import {
  CheckCircleOutlined,
  ClockCircleOutlined,
  FireOutlined,
  HistoryOutlined,
  ReloadOutlined,
  SafetyCertificateOutlined,
  SearchOutlined,
  ThunderboltOutlined,
  UserOutlined,
  WarningOutlined
} from '@ant-design/icons-vue';
import { useAuthStore } from '@/stores/auth';
import { churnApi } from '@/api/churn';

const route = useRoute();
const auth = useAuthStore();

const REPRIEVE_TEMPLATES = [
  {
    tag: '大额存单专属利率白名单',
    measure: '向支行行长申请大额存单/结构性存款专属上浮利率白名单额度，电话回访客户并测算续存综合收益对比。',
    feedback: '客户对专属上浮利率表示认可，拟于近期安排到期资金回流续存。'
  },
  {
    tag: '私行贵宾增值权益关怀',
    measure: '配置本行私人银行机场高铁贵宾厅及年度家庭健康体检权益包，邀约客户至网点财富中心一对一面谈。',
    feedback: ''
  },
  {
    tag: '对公结算费率阶梯减免',
    measure: '协同分行公司金融部出具对公结算账户手续费减免、代发薪增值权益及协定存款阶梯计息方案。',
    feedback: ''
  },
  {
    tag: '低波R2固收+到期重配',
    measure: '针对客户前期赎回理财资金，定制低波稳健型R2固收+与7天通知存款流动性组合配置计划书。',
    feedback: ''
  },
  {
    tag: '支行行长高层联动拜访',
    measure: '联合支行分管行长上门拜访企业财务负责人，深入了解近期经营现金流周期与综合授信续作需求。',
    feedback: ''
  }
];

const LOSS_REASON_TEMPLATES = [
  '他行提供更高定期存款/理财收益率',
  '竞争银行给出更低票据贴现及贷款利率',
  '企业经营迁址或集团母公司统一资金归集',
  '个人家庭购房/大额消费提现，短期无闲置资金',
  '企业经营收缩注销结算账户',
  '理财到期衔接跟进不及时，资金已转投他行'
];

const loading = ref(false);
const scanning = ref(false);
const records = ref([]);
const stats = reactive({
  totalCount: 0,
  warningCount: 0,
  reprievingCount: 0,
  confirmedCount: 0,
  recoveredCount: 0,
  atRiskAum: 0,
  thresholdDays: 180
});

const pagination = reactive({
  pageNum: 1,
  pageSize: 10,
  total: 0
});

const query = reactive({
  customerName: '',
  managerName: '',
  status: undefined
});

// 扫描结果反馈弹窗
const scanModalOpen = ref(false);
const lastScanResult = ref(null);

// 右侧暂缓流失抽屉
const drawerOpen = ref(false);
const activeChurn = ref(null);
const reprievesLoading = ref(false);
const reprieves = ref([]);
const reprieveSubmitting = ref(false);
const recovering = ref(false);
const reprieveForm = reactive({
  measureContent: '',
  resultFeedback: ''
});

// 确认流失弹窗
const confirmModalOpen = ref(false);
const confirmSubmitting = ref(false);
const confirmTarget = ref(null);
const confirmForm = reactive({
  lossReason: ''
});

const columns = [
  { title: '预警客户 / 等级', key: 'customerInfo', width: 195 },
  { title: '涉及资产 (AUM)', key: 'aumBalance', align: 'right', width: 130 },
  { title: '管户经理', key: 'managerName', width: 85 },
  { title: '未交易风险天数', key: 'riskDays', width: 150 },
  { title: '挽留跟进频次', key: 'reprieveCount', width: 95 },
  { title: '当前状态 / 节点', key: 'status', width: 115 },
  { title: '操作', key: 'action', width: 160 }
];

const recoveryRateText = computed(() => {
  const closed = Number(stats.recoveredCount || 0) + Number(stats.confirmedCount || 0);
  if (closed === 0) return '暂无已闭环记录';
  return `${Math.round((Number(stats.recoveredCount || 0) * 100) / closed)}%`;
});

function formatCurrency(val) {
  const num = Number(val || 0);
  return `¥ ${num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function formatWanYuan(val) {
  const num = Number(val || 0);
  if (num >= 10000) {
    return `${(num / 10000).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} 万元`;
  }
  return formatCurrency(num);
}

function formatDate(dateStr) {
  if (!dateStr) return '';
  return String(dateStr).slice(0, 10);
}

function levelClass(level) {
  const map = {
    战略合作伙伴: 'lvl-strategic',
    合作伙伴: 'lvl-partner',
    大客户: 'lvl-vip',
    重点开发客户: 'lvl-key',
    普通客户: 'lvl-normal'
  };
  return map[level] || 'lvl-normal';
}

function churnStatusLabel(status) {
  const map = {
    0: '预警中',
    1: '暂缓流失',
    2: '确认流失',
    3: '已挽回'
  };
  return map[status] ?? '未知';
}

function churnStatusColor(status) {
  const map = {
    0: 'warning',
    1: 'processing',
    2: 'error',
    3: 'success'
  };
  return map[status] || 'default';
}

async function fetchStats() {
  try {
    const data = await churnApi.getStats();
    if (data) {
      Object.assign(stats, data);
    }
  } catch {
    // ignore background stat error
  }
}

async function fetchList() {
  loading.value = true;
  try {
    const res = await churnApi.pageChurns({
      ...query,
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize
    });
    records.value = res?.records || [];
    pagination.total = res?.total || 0;
  } finally {
    loading.value = false;
  }
}

function refreshAll() {
  fetchStats();
  fetchList();
}

function handleSearch() {
  pagination.pageNum = 1;
  fetchList();
}

function handleReset() {
  query.customerName = '';
  query.managerName = '';
  query.status = undefined;
  pagination.pageNum = 1;
  fetchList();
}

function quickFilterStatus(targetStatus) {
  query.status = query.status === targetStatus ? undefined : targetStatus;
  pagination.pageNum = 1;
  fetchList();
}

function handleTableChange(pag) {
  pagination.pageNum = pag.current;
  pagination.pageSize = pag.pageSize;
  fetchList();
}

async function handleManualScan() {
  scanning.value = true;
  try {
    const res = await churnApi.scanWarnings();
    lastScanResult.value = res;
    scanModalOpen.value = true;
    refreshAll();
  } finally {
    scanning.value = false;
  }
}

async function openReprieveDrawer(record) {
  activeChurn.value = { ...record };
  reprieveForm.measureContent = '';
  reprieveForm.resultFeedback = '';
  drawerOpen.value = true;
  await loadReprieves(record.id);
}

async function loadReprieves(churnId) {
  reprievesLoading.value = true;
  try {
    const list = await churnApi.listReprieves(churnId);
    reprieves.value = Array.isArray(list) ? list : [];
  } finally {
    reprievesLoading.value = false;
  }
}

function applyReprieveTemplate(tpl) {
  reprieveForm.measureContent = tpl.measure;
  if (!reprieveForm.resultFeedback && tpl.feedback) {
    reprieveForm.resultFeedback = tpl.feedback;
  }
}

async function submitReprieve() {
  if (!reprieveForm.measureContent?.trim()) {
    message.warning('请填写暂缓/挽留具体执行措施');
    return;
  }
  if (!activeChurn.value?.id) return;

  reprieveSubmitting.value = true;
  try {
    await churnApi.addReprieve(activeChurn.value.id, {
      measureContent: reprieveForm.measureContent.trim(),
      resultFeedback: reprieveForm.resultFeedback?.trim() || ''
    });
    const wasWarning = activeChurn.value.status === 0;
    if (wasWarning) {
      activeChurn.value.status = 1;
    }
    reprieveForm.measureContent = '';
    reprieveForm.resultFeedback = '';
    message.success(
      wasWarning
        ? '首条暂缓措施已记录，状态已自动流转为【暂缓流失】'
        : '暂缓挽留跟进措施已追加'
    );
    await loadReprieves(activeChurn.value.id);
    refreshAll();
  } finally {
    reprieveSubmitting.value = false;
  }
}

async function handleRecoverSuccess() {
  if (!activeChurn.value?.id) return;
  recovering.value = true;
  try {
    await churnApi.recoverChurn(activeChurn.value.id, {
      remark: '经客户经理多轮挽留沟通，客户恢复活跃合作'
    });
    activeChurn.value.status = 3;
    message.success(`客户「${activeChurn.value.customerName}」已标记挽留成功，正式档案已恢复正常！`);
    refreshAll();
  } finally {
    recovering.value = false;
  }
}

function openConfirmLossModal(record) {
  confirmTarget.value = record;
  confirmForm.lossReason = '';
  confirmModalOpen.value = true;
}

function appendLossReason(reason) {
  if (!confirmForm.lossReason) {
    confirmForm.lossReason = reason;
    return;
  }
  if (!confirmForm.lossReason.includes(reason)) {
    confirmForm.lossReason = `${confirmForm.lossReason}；${reason}`;
  }
}

async function submitConfirmLoss() {
  if (!confirmForm.lossReason?.trim()) {
    message.warning('请填写或选择客户流失原因');
    return;
  }
  if (!confirmTarget.value?.id) return;

  confirmSubmitting.value = true;
  try {
    await churnApi.confirmLoss(confirmTarget.value.id, {
      lossReason: confirmForm.lossReason.trim()
    });
    message.success(`已确认客户「${confirmTarget.value.customerName}」流失并同步更新客户状态`);
    confirmModalOpen.value = false;
    if (drawerOpen.value && activeChurn.value?.id === confirmTarget.value.id) {
      activeChurn.value.status = 2;
      activeChurn.value.lossReason = confirmForm.lossReason.trim();
    }
    refreshAll();
  } finally {
    confirmSubmitting.value = false;
  }
}

onMounted(() => {
  if (route.query.customerName) {
    query.customerName = String(route.query.customerName);
  }
  refreshAll();
});
</script>

<style scoped>
.churn-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.tabular-nums {
  font-variant-numeric: tabular-nums;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.stat-card {
  background: var(--bank-card-bg, #ffffff);
  border: 1px solid var(--bank-border, #e6ecf5);
  border-radius: var(--bank-radius, 12px);
  padding: 16px 18px;
  box-shadow: 0 2px 8px rgba(11, 31, 58, 0.03);
  transition: all 0.2s ease;
}

.stat-card.clickable {
  cursor: pointer;
}

.stat-card.clickable:hover {
  border-color: #b7ccf2;
  transform: translateY(-1px);
}

.stat-card.active {
  border-color: var(--bank-primary, #1449a8);
  box-shadow: 0 0 0 2px rgba(20, 73, 168, 0.12);
}

.stat-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.stat-label {
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
}

.stat-icon {
  font-size: 16px;
}

.stat-icon.warn {
  color: #d46b08;
}

.stat-icon.info {
  color: #1449a8;
}

.stat-icon.gold {
  color: #b5811c;
}

.stat-icon.ok {
  color: #1d8348;
}

.stat-num {
  font-size: 22px;
  font-weight: 700;
  line-height: 1.25;
  color: var(--bank-navy, #0b1f3a);
}

.stat-num .unit {
  font-size: 13px;
  font-weight: 500;
  color: var(--bank-text-sub, #5c6b82);
}

.stat-num .slash {
  margin: 0 6px;
  color: #b0bccf;
  font-weight: 400;
}

.stat-foot {
  margin-top: 6px;
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
}

.warn-text {
  color: #d46b08;
}

.info-text {
  color: #1449a8;
}

.gold-text {
  color: #b5811c;
}

.ok-text {
  color: #1d8348;
}

.danger-text {
  color: #cf1322;
}

.scan-banner {
  background: linear-gradient(90deg, #f4f8ff 0%, #fdfaf2 100%);
  border: 1px solid #dde7f7;
  border-radius: 10px;
  padding: 12px 16px;
  margin-bottom: 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.scan-banner-left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.scan-badge {
  background: var(--bank-navy, #0b1f3a);
  color: #f4d58d;
  font-size: 12px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 999px;
}

.scan-text {
  font-size: 13px;
  color: var(--bank-text-main, #182436);
}

.filter-bar {
  background: #f8fafd;
  border: 1px solid var(--bank-border, #e6ecf5);
  border-radius: 10px;
  padding: 12px 14px 4px;
  margin-bottom: 16px;
}

.filter-form :deep(.ant-form-item) {
  margin-bottom: 10px;
}

.cust-cell {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.cust-top {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.cust-link {
  font-weight: 600;
  color: var(--bank-primary, #1449a8);
  cursor: pointer;
}

.cust-link:hover {
  text-decoration: underline;
}

.cust-sub {
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
}

.code-text {
  font-family: "JetBrains Mono", "SFMono-Regular", Consolas, monospace;
  font-size: 12px;
}

.sep {
  margin: 0 4px;
  color: #9aa7ba;
}

.level-pill {
  display: inline-block;
  padding: 1px 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  border: 1px solid transparent;
}

.lvl-strategic {
  background: linear-gradient(135deg, #fff9eb, #f7e6be);
  color: #875908;
  border-color: #e4c37a;
}

.lvl-partner {
  background: #f2f0ff;
  color: #4b32a8;
  border-color: #d6cffc;
}

.lvl-vip {
  background: #ebf2ff;
  color: #1449a8;
  border-color: #c2d7ff;
}

.lvl-key {
  background: #e8f8f5;
  color: #0e7c6b;
  border-color: #bcebe3;
}

.lvl-normal {
  background: #f2f5f9;
  color: #4e5d73;
  border-color: #dce3ed;
}

.aum-cell {
  line-height: 1.3;
}

.aum-main {
  font-weight: 600;
}

.aum-sub {
  font-size: 11px;
  color: var(--bank-text-sub, #5c6b82);
}

.mgr-badge {
  font-size: 13px;
  font-weight: 500;
}

.risk-cell {
  line-height: 1.4;
}

.risk-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 9px;
  border-radius: 6px;
  font-size: 12px;
  font-weight: 600;
}

.risk-pill.critical {
  background: #fff1f0;
  color: #cf1322;
  border: 1px solid #ffa39e;
}

.risk-pill.high {
  background: #fff7e6;
  color: #d46b08;
  border: 1px solid #ffd591;
}

.risk-pill.normal {
  background: #f4f6f9;
  color: #5c6b82;
  border: 1px solid #dfe5ef;
}

.last-order-sub,
.time-sub {
  font-size: 11px;
  color: var(--bank-text-sub, #5c6b82);
  margin-top: 3px;
}

.status-tag {
  margin-inline-end: 0;
  font-weight: 600;
}

/* 扫描结果弹窗 */
.scan-result-box {
  text-align: center;
  padding: 8px 4px;
}

.scan-count-circle {
  width: 96px;
  height: 96px;
  border-radius: 50%;
  margin: 4px auto 14px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}

.scan-count-circle.has-new {
  background: #fff7e6;
  border: 2px solid #faad14;
  color: #d46b08;
}

.scan-count-circle.zero-new {
  background: #f6ffed;
  border: 2px solid #73d13d;
  color: #237804;
}

.scan-count-circle .num {
  font-size: 30px;
  font-weight: 700;
  line-height: 1.1;
}

.scan-count-circle .lbl {
  font-size: 11px;
  margin-top: 2px;
}

.scan-meta {
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
  margin-bottom: 14px;
}

.new-names-box {
  background: #fffbe6;
  border: 1px solid #ffe58f;
  border-radius: 8px;
  padding: 12px;
  text-align: left;
}

.names-title {
  font-size: 12px;
  font-weight: 600;
  margin-bottom: 8px;
  color: #874d00;
}

.names-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.scan-modal-footer {
  margin-top: 18px;
  text-align: right;
}

/* 暂缓挽留抽屉 */
.churn-hero {
  background: linear-gradient(135deg, #0b1f3a 0%, #1c3a63 100%);
  color: #fff;
  border-radius: 12px;
  padding: 16px 18px;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px 16px;
  margin-bottom: 16px;
  max-width: 100%;
  box-sizing: border-box;
}

.churn-hero-title {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.churn-hero-title .c-name {
  font-size: 17px;
  font-weight: 700;
}

.churn-hero-meta {
  margin-top: 8px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.78);
}

.churn-hero-meta .code-text {
  color: #f4d58d;
}

.churn-hero-side {
  text-align: right;
  flex-shrink: 0;
}

.side-lbl {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.68);
}

.side-aum {
  font-size: 18px;
  font-weight: 700;
  color: #f4d58d;
}

.side-days {
  font-size: 12px;
  color: #ffccc7;
}

.mb-16 {
  margin-bottom: 16px;
}

.reprieve-action-card {
  background: #f7faff;
  border: 1px solid #d9e6fa;
  border-radius: 10px;
  padding: 14px 16px;
  margin-bottom: 20px;
}

.reprieve-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}

.head-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--bank-navy, #0b1f3a);
}

.recover-btn {
  background: #1d8348;
  border-color: #1d8348;
}

.recover-btn:hover {
  background: #239b56 !important;
  border-color: #239b56 !important;
}

.template-bar {
  margin-bottom: 12px;
}

.tpl-label {
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
  margin-bottom: 6px;
}

.tpl-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.tpl-chip {
  cursor: pointer;
  margin-inline-end: 0;
  background: #fff;
  border-color: #c8daf5;
  color: #1449a8;
  font-size: 12px;
  padding: 2px 8px;
}

.tpl-chip:hover {
  background: #ebf2ff;
  border-color: #1449a8;
}

.reprieve-submit-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.flow-hint {
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
}

.timeline-header {
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 14px;
  color: var(--bank-navy, #0b1f3a);
}

.reprieve-timeline {
  padding-top: 4px;
}

.tl-card {
  background: #fafbfd;
  border: 1px solid var(--bank-border, #e6ecf5);
  border-radius: 8px;
  padding: 10px 12px;
}

.tl-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.tl-time {
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
}

.compact-tag {
  margin-inline-end: 0;
  font-size: 11px;
}

.tl-measure {
  font-size: 13px;
  color: var(--bank-text-main, #182436);
  line-height: 1.55;
}

.tl-feedback {
  margin-top: 8px;
  padding: 6px 10px;
  background: #f0f5ff;
  border-left: 3px solid #1449a8;
  border-radius: 4px;
  font-size: 12px;
  color: #2a3f5f;
}

.fb-label {
  font-weight: 600;
}

.py-20 {
  padding: 20px 0;
}

/* 确认流失原因快捷标签 */
.reason-presets {
  margin-bottom: 14px;
}

.preset-label {
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
  margin-bottom: 8px;
}

.preset-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.reason-chip {
  cursor: pointer;
  margin-inline-end: 0;
  background: #fff7f6;
  border-color: #ffccc7;
  color: #a8071a;
  padding: 2px 8px;
}

.reason-chip:hover {
  background: #fff1f0;
  border-color: #cf1322;
}

@media (max-width: 1100px) {
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
