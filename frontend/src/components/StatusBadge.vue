<template>
  <span class="status-badge" :class="[`tone-${resolvedTone}`, { 'is-pulse': pulse, 'is-plain': plain }]">
    <span class="dot" aria-hidden="true" />
    <span class="label"><slot>{{ text }}</slot></span>
  </span>
</template>

<script setup>
import { computed } from 'vue';

/**
 * StatusBadge 语义化圆点状态徽章
 * 用法：
 *   <StatusBadge tone="warning" text="流失预警" pulse />
 *   <StatusBadge status="WARNING" />            // 通过业务状态码自动映射色调与文案
 *
 * tone 取值：success（稳健翡翠绿）/ warning（警告琥珀）/ danger（确认流失珊瑚红）/
 *           info（钢蓝·进行中）/ gold（私行香槟金·重点）/ neutral（中性灰）/ navy（主色）
 */
const props = defineProps({
  tone: { type: String, default: '' },
  status: { type: [String, Number], default: '' },
  text: { type: String, default: '' },
  /** 呼吸灯动效（适合“预警 / 待处理”等需要引起注意的状态） */
  pulse: { type: Boolean, default: false },
  /** 无底色纯文字 + 圆点模式（适合表格密集列） */
  plain: { type: Boolean, default: false }
});

/** 常见业务状态码到色调的映射，业务页可直接传 status */
const STATUS_TONE_MAP = {
  NORMAL: 'success',
  ACTIVE: 'success',
  ENABLED: 'success',
  SUCCESS: 'success',
  DEVELOPED: 'success',
  WARNING: 'warning',
  PENDING: 'warning',
  REPRIEVE: 'warning',
  DELAYED: 'warning',
  LOST: 'danger',
  CONFIRMED: 'danger',
  FAILED: 'danger',
  DISABLED: 'neutral',
  CLOSED: 'neutral',
  UNASSIGNED: 'neutral',
  ASSIGNED: 'info',
  DEVELOPING: 'info',
  PROCESSING: 'info',
  VIP: 'gold'
};

const resolvedTone = computed(() => {
  if (props.tone) return props.tone;
  const key = String(props.status ?? '').toUpperCase();
  return STATUS_TONE_MAP[key] || 'neutral';
});
</script>

<style scoped>
.status-badge {
  --tone: var(--bank-neutral);
  --tone-bg: var(--bank-neutral-bg);
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 22px;
  padding: 0 9px 0 8px;
  border-radius: 999px;
  background: var(--tone-bg);
  color: var(--tone);
  font-size: 12px;
  font-weight: 500;
  line-height: 1;
  white-space: nowrap;
  vertical-align: middle;
}
.status-badge.is-plain {
  padding: 0;
  background: transparent;
  height: auto;
}
.dot {
  position: relative;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--tone);
  flex-shrink: 0;
}
.is-pulse .dot::after {
  content: '';
  position: absolute;
  inset: -3px;
  border-radius: 50%;
  border: 1px solid var(--tone);
  opacity: 0;
  animation: badge-pulse 1.8s ease-out infinite;
}
@keyframes badge-pulse {
  0% {
    transform: scale(0.6);
    opacity: 0.8;
  }
  100% {
    transform: scale(1.6);
    opacity: 0;
  }
}
@media (prefers-reduced-motion: reduce) {
  .is-pulse .dot::after {
    animation: none;
  }
}

.tone-success {
  --tone: var(--bank-success);
  --tone-bg: var(--bank-success-bg);
}
.tone-warning {
  --tone: var(--bank-warning);
  --tone-bg: var(--bank-warning-bg);
}
.tone-danger {
  --tone: var(--bank-danger);
  --tone-bg: var(--bank-danger-bg);
}
.tone-info {
  --tone: var(--bank-info);
  --tone-bg: var(--bank-info-bg);
}
.tone-gold {
  --tone: var(--bank-gold-deep);
  --tone-bg: var(--bank-gold-pale);
}
.tone-navy {
  --tone: var(--bank-primary);
  --tone-bg: var(--bank-primary-soft);
}
.tone-neutral {
  --tone: var(--bank-neutral);
  --tone-bg: var(--bank-neutral-bg);
}
</style>
