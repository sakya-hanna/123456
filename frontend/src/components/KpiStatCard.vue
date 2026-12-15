<template>
  <div class="kpi-card" :class="[`tone-${tone}`, { 'is-clickable': clickable }]" @click="onClick">
    <span class="kpi-glow" aria-hidden="true" />
    <div class="kpi-head">
      <span class="kpi-title">{{ title }}</span>
      <span v-if="$slots.icon" class="kpi-icon"><slot name="icon" /></span>
      <slot v-else name="extra" />
    </div>

    <a-skeleton v-if="loading" active :paragraph="false" :title="{ width: '62%' }" class="kpi-skeleton" />
    <div v-else class="kpi-value-row">
      <span v-if="prefix" class="kpi-prefix">{{ prefix }}</span>
      <span class="kpi-value">{{ displayValue }}</span>
      <span v-if="suffix" class="kpi-suffix">{{ suffix }}</span>
    </div>

    <div v-if="hint || trend !== null || $slots.footer" class="kpi-foot">
      <span v-if="trend !== null" class="kpi-trend" :class="trendClass">
        <svg viewBox="0 0 10 10" width="9" height="9" aria-hidden="true">
          <path v-if="trend >= 0" d="M5 1.5 9 7.5H1z" fill="currentColor" />
          <path v-else d="M5 8.5 1 2.5h8z" fill="currentColor" />
        </svg>
        {{ Math.abs(trend).toFixed(1) }}%
      </span>
      <slot name="footer">
        <span class="kpi-hint">{{ hint }}</span>
      </slot>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue';

/**
 * KpiStatCard 金融指标卡
 * 示例：
 *   <KpiStatCard title="管户资产规模 AUM" :value="58000000" prefix="¥" :precision="2" tone="gold"
 *                hint="较上月" :trend="3.2">
 *     <template #icon><WalletOutlined /></template>
 *   </KpiStatCard>
 *
 * tone：navy（默认）/ gold / success / warning / danger / info
 * trend：同比/环比百分比数值，正数翡翠绿上箭头、负数珊瑚红下箭头；
 *        对“流失客户数”等越少越好的指标可设 inverse-trend 反转语义色。
 */
const props = defineProps({
  title: { type: String, required: true },
  value: { type: [Number, String], default: 0 },
  prefix: { type: String, default: '' },
  suffix: { type: String, default: '' },
  precision: { type: Number, default: 0 },
  tone: { type: String, default: 'navy' },
  hint: { type: String, default: '' },
  trend: { type: Number, default: null },
  inverseTrend: { type: Boolean, default: false },
  loading: { type: Boolean, default: false },
  /** 数值滚动动效 */
  animated: { type: Boolean, default: true },
  clickable: { type: Boolean, default: false }
});

const emit = defineEmits(['click']);

const animatedNumber = ref(0);
let rafId = 0;

const isNumeric = computed(() => props.value !== '' && props.value !== null && !Number.isNaN(Number(props.value)));

function format(n) {
  return Number(n).toLocaleString('zh-CN', {
    minimumFractionDigits: props.precision,
    maximumFractionDigits: props.precision
  });
}

const displayValue = computed(() => {
  if (!isNumeric.value) return props.value ?? '--';
  return format(props.animated ? animatedNumber.value : Number(props.value));
});

function animateTo(target) {
  cancelAnimationFrame(rafId);
  const reduce = typeof window !== 'undefined' && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
  if (!props.animated || reduce) {
    animatedNumber.value = target;
    return;
  }
  const from = animatedNumber.value;
  const duration = 900;
  const start = performance.now();
  const step = (now) => {
    const t = Math.min(1, (now - start) / duration);
    const eased = 1 - Math.pow(1 - t, 3);
    animatedNumber.value = from + (target - from) * eased;
    if (t < 1) rafId = requestAnimationFrame(step);
  };
  rafId = requestAnimationFrame(step);
}

watch(
  () => [props.value, props.loading],
  () => {
    if (isNumeric.value && !props.loading) animateTo(Number(props.value));
  },
  { immediate: true }
);

onBeforeUnmount(() => cancelAnimationFrame(rafId));

const trendClass = computed(() => {
  const up = props.trend >= 0;
  const good = props.inverseTrend ? !up : up;
  return good ? 'is-good' : 'is-bad';
});

function onClick(e) {
  if (props.clickable) emit('click', e);
}
</script>

<style scoped>
.kpi-card {
  --tone: var(--bank-primary);
  --tone-soft: var(--bank-primary-soft);
  --tone-glow: linear-gradient(90deg, #1d3e73 0%, #4f78b3 100%);
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 128px;
  padding: 18px 20px 16px;
  background: var(--bank-card-bg);
  border: 1px solid var(--bank-border);
  border-radius: var(--bank-radius);
  box-shadow: var(--bank-shadow-sm);
  transition: box-shadow 0.2s var(--bank-ease), transform 0.2s var(--bank-ease), border-color 0.2s var(--bank-ease);
}
.kpi-card:hover {
  box-shadow: var(--bank-shadow-md);
  border-color: var(--bank-border-strong);
}
.kpi-card.is-clickable {
  cursor: pointer;
}
.kpi-card.is-clickable:hover {
  transform: translateY(-1px);
}
.kpi-glow {
  position: absolute;
  inset: 0 0 auto 0;
  height: 3px;
  background: var(--tone-glow);
}
.kpi-glow::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  top: 3px;
  height: 36px;
  background: linear-gradient(180deg, var(--tone-soft) 0%, rgba(255, 255, 255, 0) 100%);
  opacity: 0.55;
  pointer-events: none;
}
.kpi-head {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.kpi-title {
  font-size: 13px;
  color: var(--bank-text-sub);
  letter-spacing: 0.02em;
}
.kpi-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: var(--tone-soft);
  color: var(--tone);
  font-size: 16px;
}
.kpi-value-row {
  position: relative;
  display: flex;
  align-items: baseline;
  gap: 4px;
  min-height: 36px;
  color: var(--bank-text-main);
  font-family: var(--bank-font-num);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}
.kpi-prefix {
  font-size: 16px;
  font-weight: 500;
  color: var(--bank-text-sub);
  margin-right: 2px;
}
.kpi-value {
  font-size: 28px;
  font-weight: 600;
  line-height: 1.15;
  letter-spacing: -0.01em;
  overflow: hidden;
  text-overflow: ellipsis;
}
.kpi-suffix {
  font-size: 13px;
  color: var(--bank-text-sub);
  font-family: var(--bank-font);
}
.kpi-skeleton {
  min-height: 36px;
}
.kpi-skeleton :deep(.ant-skeleton-title) {
  height: 26px;
  margin: 6px 0 0;
}
.kpi-foot {
  position: relative;
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: auto;
  padding-top: 10px;
  border-top: 1px dashed var(--bank-divider);
  font-size: 12px;
  color: var(--bank-text-weak);
}
.kpi-trend {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-weight: 600;
  font-family: var(--bank-font-num);
  font-variant-numeric: tabular-nums;
}
.kpi-trend.is-good {
  color: var(--bank-success);
}
.kpi-trend.is-bad {
  color: var(--bank-danger);
}
.kpi-hint {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tone-gold {
  --tone: var(--bank-gold-deep);
  --tone-soft: var(--bank-gold-pale);
  --tone-glow: linear-gradient(90deg, #9c7a40 0%, #e3c98f 100%);
}
.tone-success {
  --tone: var(--bank-success);
  --tone-soft: var(--bank-success-bg);
  --tone-glow: linear-gradient(90deg, #17694d 0%, #4fb28b 100%);
}
.tone-warning {
  --tone: var(--bank-warning);
  --tone-soft: var(--bank-warning-bg);
  --tone-glow: linear-gradient(90deg, #a96c12 0%, #e3b25c 100%);
}
.tone-danger {
  --tone: var(--bank-danger);
  --tone-soft: var(--bank-danger-bg);
  --tone-glow: linear-gradient(90deg, #a8402b 0%, #e48a76 100%);
}
.tone-info {
  --tone: var(--bank-info);
  --tone-soft: var(--bank-info-bg);
  --tone-glow: linear-gradient(90deg, #2c5888 0%, #7aa3cf 100%);
}
</style>
