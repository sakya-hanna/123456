<template>
  <div class="dashboard-cockpit">
    <a-spin :spinning="loading">
      <!-- 顶部 4 张核心 KPI 指标卡 -->
      <a-row :gutter="[16, 16]" class="kpi-row">
        <a-col :xs="24" :sm="12" :xl="6">
          <div class="page-card kpi-card accent-navy">
            <div class="kpi-header">
              <span class="kpi-title">正式客户总数</span>
              <span class="kpi-icon-box navy"><TeamOutlined /></span>
            </div>
            <div class="kpi-value-row">
              <span class="kpi-number">{{ overview.totalCustomers }}</span>
              <span class="kpi-unit">户</span>
            </div>
            <div class="kpi-footer">
              <span>正常 {{ overview.activeCustomers }} · 高价值 {{ overview.highValueCustomers }}</span>
            </div>
          </div>
        </a-col>

        <a-col :xs="24" :sm="12" :xl="6">
          <div class="page-card kpi-card accent-gold">
            <div class="kpi-header">
              <span class="kpi-title">管理资产总额 (AUM)</span>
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
              <span>高价值占比 {{ formatPercent(overview.highValueAumRatio) }}%</span>
            </div>
          </div>
        </a-col>

        <a-col :xs="24" :sm="12" :xl="6">
          <div class="page-card kpi-card accent-blue">
            <div class="kpi-header">
              <span class="kpi-title">跟进中商机</span>
              <span class="kpi-icon-box blue"><RiseOutlined /></span>
            </div>
            <div class="kpi-value-row">
              <span class="kpi-number">{{ overview.developingChances }}</span>
              <span class="kpi-unit">项</span>
            </div>
            <div class="kpi-footer">
              <span>待指派 {{ overview.unassignedChances }} · 转化率 {{ formatPercent(overview.chanceConversionRate) }}%</span>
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
              <span>已流失 {{ overview.confirmedLossCount }} · 待扫描 {{ overview.silentAlertCandidates }}</span>
            </div>
          </div>
        </a-col>
      </a-row>

      <!-- 4 大核心 ECharts 可视化图表 -->
      <a-row :gutter="[16, 16]" class="charts-row">
        <a-col :xs="24" :lg="12">
          <div class="page-card chart-card">
            <div class="section-head">
              <h3 class="section-title">客群等级分布</h3>
              <a-radio-group v-model:value="levelChartMode" size="small" button-style="solid" @change="renderLevelChart">
                <a-radio-button value="count">按户数</a-radio-button>
                <a-radio-button value="aum">按资产</a-radio-button>
              </a-radio-group>
            </div>
            <div v-if="hasCustomerData" ref="levelChartRef" class="echart-box"></div>
            <div v-else class="chart-empty-box">
              <a-empty description="暂无客户数据" />
            </div>
          </div>
        </a-col>

        <a-col :xs="24" :lg="12">
          <div class="page-card chart-card">
            <div class="section-head">
              <h3 class="section-title">营销机会转化漏斗</h3>
            </div>
            <div v-if="hasChanceData" ref="funnelChartRef" class="echart-box"></div>
            <div v-else class="chart-empty-box">
              <a-empty description="暂无商机数据" />
            </div>
          </div>
        </a-col>

        <a-col :xs="24" :lg="14">
          <div class="page-card chart-card">
            <div class="section-head">
              <h3 class="section-title">区域客户与资产分布</h3>
            </div>
            <div v-if="hasRegionData" ref="regionChartRef" class="echart-box"></div>
            <div v-else class="chart-empty-box">
              <a-empty description="暂无区域数据" />
            </div>
          </div>
        </a-col>

        <a-col :xs="24" :lg="10">
          <div class="page-card chart-card">
            <div class="section-head">
              <h3 class="section-title">客户流失状态分布</h3>
            </div>
            <div v-if="hasChurnData" ref="churnChartRef" class="echart-box"></div>
            <div v-else class="chart-empty-box">
              <a-empty description="暂无流失预警记录" />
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
