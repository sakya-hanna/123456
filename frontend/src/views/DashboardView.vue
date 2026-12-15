<template>
  <div class="dashboard-cockpit">
    <!-- 顶部银行经营驾驶舱欢迎横幅 -->
    <section class="cockpit-hero">
      <div class="hero-main">
        <div class="hero-badge-row">
          <span class="scope-pill" :class="overview.scopeMode === 'ALL' ? 'is-all' : 'is-self'">
            <SafetyCertificateOutlined />
            {{ overview.scopeMode === 'ALL' ? '全行全局数据视野 (ALL)' : '管户数据隔离视野 (SELF)' }}
          </span>
          <span class="branch-pill" v-if="authStore.user?.branchName">
            {{ authStore.user.branchName }}
          </span>
          <span class="role-pill" v-if="authStore.user?.roleName">
            {{ authStore.user.roleName }}
          </span>
        </div>

        <h1 class="hero-title">
          {{ greetingText }}，{{ authStore.user?.realName || '银行同仁' }}
        </h1>
        <p class="hero-subtitle">
          <template v-if="overview.scopeMode === 'ALL'">
            当前展示全行客户资产规模、商机推进漏斗与流失预警大盘；大客户及以上高价值客群贡献全行
            <strong>{{ formatPercent(overview.highValueAumRatio) }}%</strong> 的管理金融资产（AUM）。
          </template>
          <template v-else>
            当前已启用客户经理管户安全隔离，仅聚合您本人名下管户客户、负责商机与挽留任务；高价值客群占您管户总资产
            <strong>{{ formatPercent(overview.highValueAumRatio) }}%</strong>。
          </template>
        </p>

        <div
          v-if="overview.silentAlertCandidates > 0 && authStore.hasPerm('churn:manage:view')"
          class="proactive-risk-banner"
          @click="router.push('/customer/churn')"
        >
          <WarningOutlined class="risk-icon" />
          <span>
            主动风控提示：检测到 <strong>{{ overview.silentAlertCandidates }}</strong> 户正常存量客户已超 180 天未发生新业务交易，建议立即执行流失预警扫描
          </span>
          <span class="risk-action">前往检测 <ArrowRightOutlined /></span>
        </div>
      </div>

      <div class="hero-actions">
        <div class="quick-nav-label">核心业务快捷直达</div>
        <div class="quick-nav-grid">
          <a-button
            v-if="authStore.hasPerm('marketing:chance:view')"
            class="hero-nav-btn"
            @click="router.push('/marketing/chances')"
          >
            营销机会池
          </a-button>
          <a-button
            v-if="authStore.hasPerm('marketing:plan:manage')"
            class="hero-nav-btn"
            @click="router.push('/marketing/plans')"
          >
            客户开发计划
          </a-button>
          <a-button
            v-if="authStore.hasPerm('customer:info:manage')"
            class="hero-nav-btn"
            @click="router.push('/customer/list')"
          >
            正式客户档案
          </a-button>
          <a-button
            v-if="authStore.hasPerm('churn:manage:view')"
            class="hero-nav-btn"
            @click="router.push('/customer/churn')"
          >
            流失风控挽留
          </a-button>
          <a-button
            v-if="authStore.hasPerm('system:role')"
            class="hero-nav-btn"
            @click="router.push('/system/roles')"
          >
            权限与内控
          </a-button>
          <a-button
            type="primary"
            class="hero-refresh-btn"
            :loading="loading"
            @click="loadOverview"
          >
            <template #icon><ReloadOutlined /></template>
            刷新看板
          </a-button>
        </div>
      </div>
    </section>

    <!-- 顶部 4 张金融感核心 KPI 指标卡 -->
    <a-spin :spinning="loading">
      <a-row :gutter="[16, 16]" class="kpi-row">
        <a-col :xs="24" :sm="12" :xl="6">
          <div class="page-card kpi-card accent-navy">
            <div class="kpi-header">
              <span class="kpi-title">正式管户客户总数</span>
              <span class="kpi-icon-box navy"><TeamOutlined /></span>
            </div>
            <div class="kpi-value-row">
              <span class="kpi-number">{{ overview.totalCustomers }}</span>
              <span class="kpi-unit">户</span>
            </div>
            <div class="kpi-footer">
              <span>正常存续 <strong class="num-inline">{{ overview.activeCustomers }}</strong> 户</span>
              <span class="dot-sep">·</span>
              <span>高价值客群 <strong class="num-inline gold-text">{{ overview.highValueCustomers }}</strong> 户</span>
            </div>
          </div>
        </a-col>

        <a-col :xs="24" :sm="12" :xl="6">
          <div class="page-card kpi-card accent-gold">
            <div class="kpi-header">
              <span class="kpi-title">管理金融资产总额 (AUM)</span>
              <span class="kpi-icon-box gold"><BankOutlined /></span>
            </div>
            <a-tooltip :title="`精确资产总额：${formatCurrencyYuan(overview.totalAum)}`">
              <div class="kpi-value-row">
                <span class="kpi-prefix">¥</span>
                <span class="kpi-number">{{ formatWanAmount(overview.totalAum) }}</span>
                <span class="kpi-unit">万元</span>
              </div>
            </a-tooltip>
            <div class="kpi-footer">
              <span>正常存量 <strong class="num-inline">{{ formatWanAmount(overview.activeAum) }}</strong> 万</span>
              <span class="dot-sep">·</span>
              <span>核心占比 <strong class="num-inline gold-text">{{ formatPercent(overview.highValueAumRatio) }}%</strong></span>
            </div>
          </div>
        </a-col>

        <a-col :xs="24" :sm="12" :xl="6">
          <div class="page-card kpi-card accent-blue">
            <div class="kpi-header">
              <span class="kpi-title">跟进开发中商机</span>
              <span class="kpi-icon-box blue"><RiseOutlined /></span>
            </div>
            <div class="kpi-value-row">
              <span class="kpi-number">{{ overview.developingChances }}</span>
              <span class="kpi-unit">项</span>
            </div>
            <div class="kpi-footer">
              <span>待指派线索 <strong class="num-inline">{{ overview.unassignedChances }}</strong> 项</span>
              <span class="dot-sep">·</span>
              <span>归档转化率 <strong class="num-inline emerald-text">{{ formatPercent(overview.chanceConversionRate) }}%</strong></span>
            </div>
          </div>
        </a-col>

        <a-col :xs="24" :sm="12" :xl="6">
          <div class="page-card kpi-card accent-amber">
            <div class="kpi-header">
              <span class="kpi-title">待处置流失预警</span>
              <span class="kpi-icon-box amber"><AlertOutlined /></span>
            </div>
            <div class="kpi-value-row">
              <span class="kpi-number" :class="{ 'amber-text': overview.pendingChurnWarnings > 0 }">
                {{ overview.pendingChurnWarnings }}
              </span>
              <span class="kpi-unit">户</span>
            </div>
            <div class="kpi-footer">
              <span>已确认流失 <strong class="num-inline coral-text">{{ overview.confirmedLossCount }}</strong> 户</span>
              <span class="dot-sep">·</span>
              <span>沉默待扫描 <strong class="num-inline">{{ overview.silentAlertCandidates }}</strong> 户</span>
            </div>
          </div>
        </a-col>
      </a-row>

      <!-- 中部 4 大自适应 ECharts 可视化图表 -->
      <a-row :gutter="[16, 16]" class="charts-row">
        <!-- 图表 1：五级客户构成环形图 -->
        <a-col :xs="24" :lg="12">
          <div class="page-card chart-card">
            <div class="section-head">
              <div>
                <h3 class="section-title">五级客群结构与资产分层</h3>
                <p class="section-desc">覆盖普通客户至战略合作伙伴的客群梯队及对应 AUM 分布</p>
              </div>
              <a-radio-group v-model:value="levelChartMode" size="small" button-style="solid" @change="renderLevelChart">
                <a-radio-button value="count">按客户户数</a-radio-button>
                <a-radio-button value="aum">按资产规模</a-radio-button>
              </a-radio-group>
            </div>
            <div v-if="hasCustomerData" ref="levelChartRef" class="echart-box"></div>
            <div v-else class="chart-empty-box">
              <a-empty description="当前视角下暂无正式客户分层数据" />
            </div>
          </div>
        </a-col>

        <!-- 图表 2：营销机会转化漏斗图 -->
        <a-col :xs="24" :lg="12">
          <div class="page-card chart-card">
            <div class="section-head">
              <div>
                <h3 class="section-title">营销商机全周期转化漏斗</h3>
                <p class="section-desc">从线索录入、主管指派、开发跟进到归档转正的推进效能</p>
              </div>
              <a-tag color="processing" class="metric-tag">
                归档转化率 {{ formatPercent(overview.chanceConversionRate) }}%
              </a-tag>
            </div>
            <div v-if="hasChanceData" ref="funnelChartRef" class="echart-box"></div>
            <div v-else class="chart-empty-box">
              <a-empty description="当前视角下暂无营销商机数据" />
            </div>
          </div>
        </a-col>

        <!-- 图表 3：地区客户与资产柱线双轴图 -->
        <a-col :xs="24" :lg="14">
          <div class="page-card chart-card">
            <div class="section-head">
              <div>
                <h3 class="section-title">重点区域客户密度与 AUM 规模分布</h3>
                <p class="section-desc">左轴展示区域管理资产规模（万元），右轴展示管户数量（户）</p>
              </div>
              <span class="unit-hint">单位：万元 / 户</span>
            </div>
            <div v-if="hasRegionData" ref="regionChartRef" class="echart-box"></div>
            <div v-else class="chart-empty-box">
              <a-empty description="当前视角下暂无地区客户资产分布数据" />
            </div>
          </div>
        </a-col>

        <!-- 图表 4：客户流失风控状态分布图 -->
        <a-col :xs="24" :lg="10">
          <div class="page-card chart-card">
            <div class="section-head">
              <div>
                <h3 class="section-title">客户流失预警与挽留闭环分布</h3>
                <p class="section-desc">预警中、暂缓挽留、已确认流失与成功挽回各阶段态势</p>
              </div>
              <a-button
                v-if="authStore.hasPerm('churn:manage:view')"
                type="link"
                size="small"
                @click="router.push('/customer/churn')"
              >
                管理流失池
              </a-button>
            </div>
            <div v-if="hasChurnData" ref="churnChartRef" class="echart-box"></div>
            <div v-else class="chart-empty-box">
              <a-empty description="当前管户运行稳健，暂无客户流失预警记录" />
            </div>
          </div>
        </a-col>
      </a-row>

      <!-- 底部双栏：待关注流失预警清单 & 近期操作动态 -->
      <a-row :gutter="[16, 16]" class="bottom-row">
        <a-col :xs="24" :xl="13">
          <div class="page-card panel-card">
            <div class="section-head">
              <div>
                <h3 class="section-title">待关注高价值流失预警清单 (Top 5)</h3>
                <p class="section-desc">按受影响客户 AUM 资产规模降序排列，优先保障核心客户留存</p>
              </div>
              <a-button
                v-if="authStore.hasPerm('churn:manage:view')"
                type="link"
                size="small"
                @click="router.push('/customer/churn')"
              >
                前往挽留工作台 <ArrowRightOutlined />
              </a-button>
            </div>

            <div v-if="overview.topChurnWarnings?.length" class="warning-list">
              <div
                v-for="item in overview.topChurnWarnings"
                :key="item.id"
                class="warning-item"
              >
                <div class="warning-left">
                  <div class="warning-title-line">
                    <span class="customer-name">{{ item.customerName }}</span>
                    <span class="customer-no">{{ item.customerNo }}</span>
                    <a-tag :color="levelTagColor(item.customerLevel)" class="compact-tag">
                      {{ item.customerLevel }}
                    </a-tag>
                  </div>
                  <div class="warning-meta-line">
                    <span>管户经理：<strong>{{ item.managerName || '—' }}</strong></span>
                    <span class="dot-sep">·</span>
                    <span>上次交易：{{ formatDate(item.lastOrderTime) }}</span>
                    <span class="dot-sep">·</span>
                    <span>预警时间：{{ formatDate(item.warningTime) }}</span>
                  </div>
                </div>
                <div class="warning-right">
                  <div class="warning-aum">
                    <span class="aum-caption">涉及 AUM</span>
                    <span class="aum-amount">{{ formatCurrencyYuan(item.aumBalance) }}</span>
                  </div>
                  <span class="churn-badge" :class="item.status === 0 ? 'is-warning' : 'is-reprieving'">
                    {{ item.statusLabel }}
                  </span>
                </div>
              </div>
            </div>
            <div v-else class="panel-empty">
              <CheckCircleOutlined class="healthy-icon" />
              <div class="healthy-title">当前无待处置流失预警客户</div>
              <div class="healthy-sub">管户客群资产关系保持稳定，可定期执行超期未交易客户扫描</div>
            </div>
          </div>
        </a-col>

        <a-col :xs="24" :xl="11">
          <div class="page-card panel-card">
            <div class="section-head">
              <div>
                <h3 class="section-title">近期关键业务与内控动态</h3>
                <p class="section-desc">
                  {{ overview.scopeMode === 'ALL' ? '全行最新 8 条核心业务流转与权限审计记录' : '与您相关的最新 8 条商机指派及业务操作记录' }}
                </p>
              </div>
              <a-button
                v-if="authStore.hasPerm('system:log')"
                type="link"
                size="small"
                @click="router.push('/system/logs')"
              >
                全部审计日志 <ArrowRightOutlined />
              </a-button>
            </div>

            <div v-if="overview.recentLogs?.length" class="activity-feed">
              <div v-for="log in overview.recentLogs" :key="log.id" class="activity-row">
                <div class="activity-dot" :class="moduleDotClass(log.module)"></div>
                <div class="activity-body">
                  <div class="activity-top">
                    <div class="activity-badges">
                      <span class="module-pill">{{ log.module }}</span>
                      <span class="action-text">{{ log.action }}</span>
                    </div>
                    <span class="activity-time">
                      <ClockCircleOutlined /> {{ formatDateTime(log.createdAt) }}
                    </span>
                  </div>
                  <div class="activity-desc">
                    <span class="operator-chip" v-if="log.operatorName">{{ log.operatorName }}</span>
                    {{ log.targetDesc }}
                  </div>
                </div>
              </div>
            </div>
            <div v-else class="panel-empty">
              <FileSearchOutlined class="healthy-icon muted" />
              <div class="healthy-title">暂无近期操作动态</div>
            </div>
          </div>
        </a-col>
      </a-row>
    </a-spin>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount, nextTick } from 'vue';
import { useRouter } from 'vue-router';
import dayjs from 'dayjs';
import * as echarts from 'echarts';
import {
  ReloadOutlined,
  TeamOutlined,
  BankOutlined,
  RiseOutlined,
  AlertOutlined,
  ArrowRightOutlined,
  SafetyCertificateOutlined,
  ClockCircleOutlined,
  FileSearchOutlined,
  CheckCircleOutlined,
  WarningOutlined
} from '@ant-design/icons-vue';
import { useAuthStore } from '@/stores/auth';
import { dashboardApi } from '@/api/dashboard';

const router = useRouter();
const authStore = useAuthStore();

const loading = ref(false);
const levelChartMode = ref('count');

const overview = reactive({
  scopeMode: 'SELF',
  scopeLabel: '',
  branchName: '',
  totalCustomers: 0,
  activeCustomers: 0,
  totalAum: 0,
  activeAum: 0,
  developingChances: 0,
  unassignedChances: 0,
  chanceConversionRate: 0,
  pendingChurnWarnings: 0,
  confirmedLossCount: 0,
  highValueCustomers: 0,
  highValueAumRatio: 0,
  silentAlertCandidates: 0,
  customerLevelStats: [],
  regionStats: [],
  chanceFunnelStats: [],
  churnStatusStats: [],
  topChurnWarnings: [],
  recentLogs: []
});

const levelChartRef = ref(null);
const funnelChartRef = ref(null);
const regionChartRef = ref(null);
const churnChartRef = ref(null);

let levelChart = null;
let funnelChart = null;
let regionChart = null;
let churnChart = null;
let resizeObserver = null;

const greetingText = computed(() => {
  const h = new Date().getHours();
  if (h < 9) return '早安';
  if (h < 12) return '上午好';
  if (h < 14) return '中午好';
  if (h < 18) return '下午好';
  return '晚上好';
});

const hasCustomerData = computed(() =>
  overview.customerLevelStats?.some((i) => Number(i.count) > 0 || Number(i.aum) > 0)
);
const hasChanceData = computed(() =>
  overview.chanceFunnelStats?.some((i) => Number(i.count) > 0)
);
const hasRegionData = computed(() =>
  overview.regionStats && overview.regionStats.length > 0
);
const hasChurnData = computed(() =>
  overview.churnStatusStats?.some((i) => Number(i.count) > 0)
);

function formatWanAmount(val) {
  const num = Number(val || 0) / 10000;
  return num.toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  });
}

function formatCurrencyYuan(val) {
  const num = Number(val || 0);
  return `¥ ${num.toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })}`;
}

function formatPercent(val) {
  return Number(val || 0).toFixed(2);
}

function formatDate(val) {
  if (!val) return '—';
  const d = dayjs(val);
  return d.isValid() ? d.format('YYYY-MM-DD') : String(val);
}

function formatDateTime(val) {
  if (!val) return '—';
  const d = dayjs(val);
  return d.isValid() ? d.format('YYYY-MM-DD HH:mm:ss') : String(val);
}

function levelTagColor(level) {
  const map = {
    战略合作伙伴: 'gold',
    合作伙伴: 'geekblue',
    大客户: 'blue',
    重点开发客户: 'cyan',
    普通客户: 'default'
  };
  return map[level] || 'default';
}

function moduleDotClass(moduleName) {
  if (!moduleName) return 'is-navy';
  if (moduleName.includes('流失')) return 'is-amber';
  if (moduleName.includes('权限') || moduleName.includes('用户')) return 'is-gold';
  if (moduleName.includes('开发') || moduleName.includes('客户')) return 'is-emerald';
  return 'is-navy';
}

function ensureChart(domEl, existingInstance) {
  if (!domEl) {
    if (existingInstance) {
      existingInstance.dispose();
    }
    return null;
  }
  if (existingInstance && existingInstance.getDom() !== domEl) {
    existingInstance.dispose();
    existingInstance = null;
  }
  return existingInstance || echarts.init(domEl);
}

function renderLevelChart() {
  if (!hasCustomerData.value) {
    if (levelChart) {
      levelChart.dispose();
      levelChart = null;
    }
    return;
  }
  levelChart = ensureChart(levelChartRef.value, levelChart);
  if (!levelChart) return;

  const palette = ['#7b8ea8', '#3b7ddd', '#1449a8', '#0e7490', '#c89b3c'];
  const isAum = levelChartMode.value === 'aum';

  const seriesData = overview.customerLevelStats.map((item, idx) => ({
    name: item.level,
    value: isAum ? Number((Number(item.aum || 0) / 10000).toFixed(2)) : Number(item.count || 0),
    rawCount: Number(item.count || 0),
    rawAum: Number(item.aum || 0),
    itemStyle: { color: palette[idx % palette.length] }
  }));

  levelChart.setOption({
    tooltip: {
      trigger: 'item',
      backgroundColor: '#0b1f3a',
      borderColor: '#1f3b63',
      textStyle: { color: '#f8fafc', fontSize: 12 },
      formatter: (params) => {
        const d = params.data;
        const wan = (d.rawAum / 10000).toLocaleString('zh-CN', {
          minimumFractionDigits: 2,
          maximumFractionDigits: 2
        });
        return `
          <div style="font-weight:600;margin-bottom:4px;color:#e5c36b">${d.name}</div>
          <div>客户数量：<b>${d.rawCount}</b> 户</div>
          <div>AUM 规模：<b>¥ ${wan} 万</b></div>
          <div>当前占比：<b>${params.percent}%</b></div>
        `;
      }
    },
    legend: {
      orient: 'vertical',
      right: '4%',
      top: 'middle',
      icon: 'circle',
      itemWidth: 9,
      itemHeight: 9,
      itemGap: 14,
      textStyle: { color: '#334155', fontSize: 12 },
      formatter: (name) => {
        const found = overview.customerLevelStats.find((s) => s.level === name);
        if (!found) return name;
        if (isAum) {
          const wan = (Number(found.aum || 0) / 10000).toFixed(0);
          return `${name}  (${wan}万)`;
        }
        return `${name}  (${found.count}户)`;
      }
    },
    title: {
      text: isAum ? `${formatWanAmount(overview.totalAum)}` : `${overview.totalCustomers}`,
      subtext: isAum ? '总资产 (万元)' : '管户总数 (户)',
      left: '34%',
      top: '42%',
      textAlign: 'center',
      textStyle: {
        fontSize: isAum ? 17 : 24,
        fontWeight: 700,
        color: '#0b1f3a',
        fontFamily: 'Consolas, "SF Mono", Menlo, monospace'
      },
      subtextStyle: {
        fontSize: 12,
        color: '#64748b'
      }
    },
    series: [
      {
        name: '五级客群构成',
        type: 'pie',
        radius: ['52%', '76%'],
        center: ['35%', '50%'],
        avoidLabelOverlap: true,
        itemStyle: {
          borderRadius: 6,
          borderColor: '#ffffff',
          borderWidth: 2
        },
        label: { show: false },
        emphasis: {
          scale: true,
          scaleSize: 6
        },
        data: seriesData
      }
    ]
  });
}

function renderFunnelChart() {
  if (!hasChanceData.value) {
    if (funnelChart) {
      funnelChart.dispose();
      funnelChart = null;
    }
    return;
  }
  funnelChart = ensureChart(funnelChartRef.value, funnelChart);
  if (!funnelChart) return;

  const colorMap = {
    TOTAL: '#0f2942',
    ASSIGNED: '#1449a8',
    DEVELOPING: '#2b6cb0',
    DEV_SUCCESS: '#0d9488',
    DEV_FAILED: '#94a3b8'
  };

  const maxCount = Math.max(
    1,
    ...overview.chanceFunnelStats.map((i) => Number(i.count || 0))
  );

  const data = overview.chanceFunnelStats.map((item) => ({
    name: item.stage,
    value: Number(item.count || 0),
    itemStyle: {
      color: colorMap[item.code] || '#1449a8',
      borderColor: '#ffffff',
      borderWidth: 2
    }
  }));

  funnelChart.setOption({
    tooltip: {
      trigger: 'item',
      backgroundColor: '#0b1f3a',
      borderColor: '#1f3b63',
      textStyle: { color: '#f8fafc', fontSize: 12 },
      formatter: (p) => {
        const ratio = ((Number(p.value) / maxCount) * 100).toFixed(1);
        return `<div style="font-weight:600;color:#e5c36b">${p.name}</div><div>商机数量：<b>${p.value}</b> 项（占总线索 ${ratio}%）</div>`;
      }
    },
    series: [
      {
        name: '商机转化漏斗',
        type: 'funnel',
        left: '10%',
        top: 18,
        bottom: 18,
        width: '72%',
        min: 0,
        max: maxCount,
        minSize: '18%',
        maxSize: '96%',
        sort: 'none',
        gap: 4,
        label: {
          show: true,
          position: 'right',
          color: '#1e293b',
          fontSize: 12,
          formatter: '{b}：{c} 项'
        },
        labelLine: {
          length: 16,
          lineStyle: { color: '#cbd5e1', width: 1 }
        },
        data
      }
    ]
  });
}

function renderRegionChart() {
  if (!hasRegionData.value) {
    if (regionChart) {
      regionChart.dispose();
      regionChart = null;
    }
    return;
  }
  regionChart = ensureChart(regionChartRef.value, regionChart);
  if (!regionChart) return;

  const regions = overview.regionStats.map((r) => r.region);
  const aumWanList = overview.regionStats.map((r) =>
    Number((Number(r.aum || 0) / 10000).toFixed(2))
  );
  const countList = overview.regionStats.map((r) => Number(r.count || 0));

  regionChart.setOption({
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      backgroundColor: '#0b1f3a',
      borderColor: '#1f3b63',
      textStyle: { color: '#f8fafc', fontSize: 12 }
    },
    legend: {
      top: 0,
      left: 'center',
      textStyle: { color: '#475569', fontSize: 12 },
      data: ['AUM 资产规模 (万元)', '管户数量 (户)']
    },
    grid: {
      left: 16,
      right: 16,
      top: 48,
      bottom: 12,
      containLabel: true
    },
    xAxis: {
      type: 'category',
      data: regions,
      axisLine: { lineStyle: { color: '#cbd5e1' } },
      axisLabel: { color: '#334155', fontSize: 12 }
    },
    yAxis: [
      {
        type: 'value',
        name: '万元',
        nameGap: 14,
        nameTextStyle: { color: '#64748b', fontSize: 11 },
        splitLine: { lineStyle: { color: '#eef2f7', type: 'dashed' } },
        axisLabel: { color: '#64748b', fontSize: 11 }
      },
      {
        type: 'value',
        name: '户数',
        nameGap: 14,
        minInterval: 1,
        nameTextStyle: { color: '#64748b', fontSize: 11 },
        splitLine: { show: false },
        axisLabel: { color: '#64748b', fontSize: 11 }
      }
    ],
    series: [
      {
        name: 'AUM 资产规模 (万元)',
        type: 'bar',
        barMaxWidth: 34,
        yAxisIndex: 0,
        itemStyle: {
          borderRadius: [6, 6, 0, 0],
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: '#1449a8' },
            { offset: 1, color: '#0b1f3a' }
          ])
        },
        data: aumWanList
      },
      {
        name: '管户数量 (户)',
        type: 'line',
        yAxisIndex: 1,
        smooth: true,
        symbol: 'circle',
        symbolSize: 8,
        lineStyle: { width: 2.5, color: '#c89b3c' },
        itemStyle: {
          color: '#c89b3c',
          borderColor: '#ffffff',
          borderWidth: 2
        },
        data: countList
      }
    ]
  });
}

function renderChurnChart() {
  if (!hasChurnData.value) {
    if (churnChart) {
      churnChart.dispose();
      churnChart = null;
    }
    return;
  }
  churnChart = ensureChart(churnChartRef.value, churnChart);
  if (!churnChart) return;

  const statusColorMap = {
    0: '#d97706',
    1: '#1d5fd1',
    2: '#dc2626',
    3: '#059669'
  };

  const labels = overview.churnStatusStats.map((s) => s.label);
  const barData = overview.churnStatusStats.map((s) => ({
    value: Number(s.count || 0),
    itemStyle: {
      color: statusColorMap[s.status] || '#1449a8',
      borderRadius: [0, 6, 6, 0]
    }
  }));

  churnChart.setOption({
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      backgroundColor: '#0b1f3a',
      borderColor: '#1f3b63',
      textStyle: { color: '#f8fafc', fontSize: 12 },
      formatter: (params) => {
        const p = params[0];
        return `<div style="font-weight:600;color:#e5c36b">${p.name}</div><div>客户数量：<b>${p.value}</b> 户</div>`;
      }
    },
    grid: {
      left: 14,
      right: 36,
      top: 16,
      bottom: 12,
      containLabel: true
    },
    xAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: '#eef2f7', type: 'dashed' } },
      axisLabel: { color: '#64748b', fontSize: 11 }
    },
    yAxis: {
      type: 'category',
      inverse: true,
      data: labels,
      axisLine: { lineStyle: { color: '#cbd5e1' } },
      axisTick: { show: false },
      axisLabel: { color: '#1e293b', fontWeight: 500, fontSize: 12 }
    },
    series: [
      {
        name: '客户数',
        type: 'bar',
        barWidth: 22,
        label: {
          show: true,
          position: 'right',
          formatter: '{c} 户',
          color: '#334155',
          fontWeight: 600
        },
        data: barData
      }
    ]
  });
}

function renderAllCharts() {
  renderLevelChart();
  renderFunnelChart();
  renderRegionChart();
  renderChurnChart();
}

function handleResize() {
  levelChart?.resize();
  funnelChart?.resize();
  regionChart?.resize();
  churnChart?.resize();
}

async function loadOverview() {
  loading.value = true;
  try {
    const data = await dashboardApi.getOverview();
    Object.assign(overview, data || {});
    await nextTick();
    renderAllCharts();
  } finally {
    loading.value = false;
  }
}

onMounted(async () => {
  await loadOverview();
  window.addEventListener('resize', handleResize);
  if (typeof ResizeObserver !== 'undefined') {
    resizeObserver = new ResizeObserver(() => handleResize());
    [levelChartRef.value, funnelChartRef.value, regionChartRef.value, churnChartRef.value]
      .filter(Boolean)
      .forEach((el) => resizeObserver.observe(el));
  }
});

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize);
  if (resizeObserver) {
    resizeObserver.disconnect();
    resizeObserver = null;
  }
  if (levelChart) {
    levelChart.dispose();
    levelChart = null;
  }
  if (funnelChart) {
    funnelChart.dispose();
    funnelChart = null;
  }
  if (regionChart) {
    regionChart.dispose();
    regionChart = null;
  }
  if (churnChart) {
    churnChart.dispose();
    churnChart = null;
  }
});
</script>

<style scoped>
.dashboard-cockpit {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.cockpit-hero {
  position: relative;
  overflow: hidden;
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
  padding: 24px 28px;
  border-radius: var(--bank-radius, 12px);
  background: linear-gradient(132deg, #09192f 0%, #102a4c 55%, #173d6d 100%);
  border: 1px solid rgba(200, 155, 60, 0.28);
  box-shadow: 0 10px 28px rgba(11, 31, 58, 0.14);
  color: #f8fafc;
}

.cockpit-hero::after {
  content: '';
  position: absolute;
  right: -60px;
  top: -80px;
  width: 280px;
  height: 280px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(200, 155, 60, 0.2) 0%, rgba(200, 155, 60, 0) 70%);
  pointer-events: none;
}

.hero-main {
  flex: 1 1 480px;
  min-width: 280px;
  z-index: 1;
}

.hero-badge-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.scope-pill,
.branch-pill,
.role-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 3px 11px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
  letter-spacing: 0.2px;
}

.scope-pill.is-all {
  background: rgba(200, 155, 60, 0.2);
  border: 1px solid rgba(229, 195, 107, 0.5);
  color: #f3d689;
}

.scope-pill.is-self {
  background: rgba(56, 189, 248, 0.16);
  border: 1px solid rgba(125, 211, 252, 0.42);
  color: #bae6fd;
}

.branch-pill {
  background: rgba(255, 255, 255, 0.1);
  color: #e2e8f0;
}

.role-pill {
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(255, 255, 255, 0.15);
  color: #cbd5e1;
}

.hero-title {
  margin: 0 0 6px;
  font-size: 22px;
  font-weight: 700;
  color: #ffffff;
  letter-spacing: 0.4px;
}

.hero-subtitle {
  margin: 0;
  font-size: 13.5px;
  line-height: 1.65;
  color: #cbd5e1;
  max-width: 720px;
}

.hero-subtitle strong {
  color: #f3d689;
  font-variant-numeric: tabular-nums;
}

.proactive-risk-banner {
  margin-top: 12px;
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding: 7px 14px;
  border-radius: 8px;
  background: rgba(217, 119, 6, 0.18);
  border: 1px solid rgba(251, 191, 36, 0.42);
  color: #fde68a;
  font-size: 12.5px;
  cursor: pointer;
  transition: background 0.2s ease, transform 0.2s ease;
}

.proactive-risk-banner:hover {
  background: rgba(217, 119, 6, 0.28);
  transform: translateX(2px);
}

.risk-icon {
  color: #fbbf24;
}

.risk-action {
  font-weight: 600;
  color: #fef3c7;
  margin-left: 4px;
}

.hero-actions {
  z-index: 1;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
}

.quick-nav-label {
  font-size: 11.5px;
  text-transform: uppercase;
  letter-spacing: 1px;
  color: #94a3b8;
}

.quick-nav-grid {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
  max-width: 390px;
}

.hero-nav-btn {
  background: rgba(255, 255, 255, 0.08);
  border-color: rgba(255, 255, 255, 0.2);
  color: #f1f5f9;
  font-size: 12.5px;
}

.hero-nav-btn:hover {
  background: rgba(200, 155, 60, 0.22) !important;
  border-color: #e5c36b !important;
  color: #ffffff !important;
}

.hero-refresh-btn {
  background: linear-gradient(135deg, #d8b25c 0%, #c89b3c 100%) !important;
  border-color: #e5c36b !important;
  color: #0b1f3a !important;
  font-weight: 600;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.22);
}

.hero-refresh-btn:hover,
.hero-refresh-btn:focus {
  background: linear-gradient(135deg, #e5c36b 0%, #d4a644 100%) !important;
  border-color: #f3d689 !important;
  color: #0b1f3a !important;
}

/* KPI 指标卡 */
.kpi-row,
.charts-row {
  margin-bottom: 16px;
}

.kpi-card {
  position: relative;
  overflow: hidden;
  padding: 18px 20px;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.kpi-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 20px rgba(11, 31, 58, 0.08);
}

.kpi-card::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 3px;
}

.kpi-card.accent-navy::before {
  background: linear-gradient(90deg, #0b1f3a, #1d5fd1);
}

.kpi-card.accent-gold::before {
  background: linear-gradient(90deg, #b6862c, #e5c36b);
}

.kpi-card.accent-blue::before {
  background: linear-gradient(90deg, #1449a8, #0e7490);
}

.kpi-card.accent-amber::before {
  background: linear-gradient(90deg, #d97706, #f59e0b);
}

.kpi-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.kpi-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--bank-text-sub, #5c6b82);
}

.kpi-icon-box {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
}

.kpi-icon-box.navy {
  background: rgba(11, 31, 58, 0.07);
  color: #0b1f3a;
}

.kpi-icon-box.gold {
  background: rgba(200, 155, 60, 0.14);
  color: #a6791e;
}

.kpi-icon-box.blue {
  background: rgba(20, 73, 168, 0.1);
  color: #1449a8;
}

.kpi-icon-box.amber {
  background: rgba(217, 119, 6, 0.12);
  color: #d97706;
}

.kpi-value-row {
  display: flex;
  align-items: baseline;
  gap: 5px;
  margin-bottom: 12px;
  font-variant-numeric: tabular-nums;
}

.kpi-prefix {
  font-size: 16px;
  font-weight: 700;
  color: #0b1f3a;
}

.kpi-number {
  font-size: 28px;
  line-height: 1.15;
  font-weight: 700;
  color: #0b1f3a;
  font-family: "DIN Alternate", Consolas, "SF Mono", "Segoe UI", sans-serif;
  font-variant-numeric: tabular-nums;
}

.kpi-unit {
  font-size: 12.5px;
  color: #64748b;
  font-weight: 500;
}

.kpi-footer {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  padding-top: 10px;
  border-top: 1px dashed #e6ecf5;
  font-size: 12px;
  color: #64748b;
}

.num-inline {
  font-variant-numeric: tabular-nums;
  color: #1e293b;
}

.gold-text {
  color: #a6791e;
}

.emerald-text {
  color: #059669;
}

.amber-text {
  color: #d97706;
}

.coral-text {
  color: #dc2626;
}

.dot-sep {
  color: #cbd5e1;
}

/* 图表与底部双栏卡片 */
.chart-card,
.panel-card {
  height: 100%;
  display: flex;
  flex-direction: column;
}

.section-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.section-title {
  margin: 0;
  font-size: 15.5px;
  font-weight: 700;
  color: #0b1f3a;
}

.section-desc {
  margin: 3px 0 0;
  font-size: 12px;
  color: #64748b;
}

.unit-hint {
  font-size: 12px;
  color: #94a3b8;
  white-space: nowrap;
}

.metric-tag {
  font-variant-numeric: tabular-nums;
  font-weight: 600;
}

.echart-box {
  width: 100%;
  height: 290px;
}

.chart-empty-box {
  height: 290px;
  display: flex;
  align-items: center;
  justify-content: center;
}

/* 高关注流失预警清单 */
.warning-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.warning-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 10px;
  background: #f8fafd;
  border: 1px solid #e7edf6;
  transition: border-color 0.2s ease, background 0.2s ease;
}

.warning-item:hover {
  border-color: #c89b3c;
  background: #fffdf8;
}

.warning-title-line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}

.customer-name {
  font-size: 14px;
  font-weight: 600;
  color: #0b1f3a;
}

.customer-no {
  font-size: 11.5px;
  font-family: Consolas, "SF Mono", monospace;
  color: #64748b;
  background: #eef2f8;
  padding: 1px 6px;
  border-radius: 4px;
}

.compact-tag {
  margin-inline-end: 0;
  font-size: 11.5px;
}

.warning-meta-line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #64748b;
}

.warning-right {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-shrink: 0;
}

.warning-aum {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
}

.aum-caption {
  font-size: 11px;
  color: #94a3b8;
}

.aum-amount {
  font-size: 13.5px;
  font-weight: 700;
  color: #0b1f3a;
  font-variant-numeric: tabular-nums;
}

.churn-badge {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
}

.churn-badge.is-warning {
  background: rgba(217, 119, 6, 0.12);
  color: #b45309;
  border: 1px solid rgba(217, 119, 6, 0.28);
}

.churn-badge.is-reprieving {
  background: rgba(20, 73, 168, 0.1);
  color: #1449a8;
  border: 1px solid rgba(20, 73, 168, 0.24);
}

/* 近期操作动态时间流 */
.activity-feed {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.activity-row {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  padding: 9px 12px;
  border-radius: 9px;
  background: #f8fafd;
  border: 1px solid #edf2f8;
}

.activity-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  margin-top: 6px;
  flex-shrink: 0;
}

.activity-dot.is-navy {
  background: #1449a8;
  box-shadow: 0 0 0 3px rgba(20, 73, 168, 0.14);
}

.activity-dot.is-gold {
  background: #c89b3c;
  box-shadow: 0 0 0 3px rgba(200, 155, 60, 0.18);
}

.activity-dot.is-amber {
  background: #d97706;
  box-shadow: 0 0 0 3px rgba(217, 119, 6, 0.16);
}

.activity-dot.is-emerald {
  background: #059669;
  box-shadow: 0 0 0 3px rgba(5, 150, 105, 0.16);
}

.activity-body {
  flex: 1;
  min-width: 0;
}

.activity-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  margin-bottom: 3px;
}

.activity-badges {
  display: flex;
  align-items: center;
  gap: 7px;
}

.module-pill {
  padding: 1px 7px;
  border-radius: 4px;
  background: #e8effa;
  color: #1449a8;
  font-size: 11.5px;
  font-weight: 600;
}

.action-text {
  font-size: 12.5px;
  font-weight: 600;
  color: #0b1f3a;
}

.activity-time {
  font-size: 11.5px;
  color: #94a3b8;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.activity-desc {
  font-size: 12.5px;
  color: #475569;
  line-height: 1.5;
  word-break: break-word;
}

.operator-chip {
  display: inline-block;
  margin-right: 5px;
  font-weight: 600;
  color: #1e293b;
}

.panel-empty {
  flex: 1;
  min-height: 220px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 28px 16px;
}

.healthy-icon {
  font-size: 34px;
  color: #059669;
  margin-bottom: 10px;
}

.healthy-icon.muted {
  color: #94a3b8;
}

.healthy-title {
  font-size: 14px;
  font-weight: 600;
  color: #1e293b;
  margin-bottom: 4px;
}

.healthy-sub {
  font-size: 12.5px;
  color: #64748b;
}

@media (max-width: 768px) {
  .hero-actions {
    align-items: flex-start;
  }
  .quick-nav-grid {
    justify-content: flex-start;
  }
  .warning-item {
    flex-direction: column;
    align-items: flex-start;
  }
  .warning-right {
    width: 100%;
    justify-content: space-between;
  }
}
</style>
