<template>
  <svg
    class="brand-logo"
    :width="size"
    :height="size"
    viewBox="0 0 48 48"
    role="img"
    aria-label="Bank CRM 品牌徽标"
    xmlns="http://www.w3.org/2000/svg"
  >
    <defs>
      <linearGradient :id="`${uid}-tile`" x1="0" y1="0" x2="48" y2="48" gradientUnits="userSpaceOnUse">
        <stop offset="0" stop-color="#1f3d6c" />
        <stop offset="1" stop-color="#081629" />
      </linearGradient>
      <linearGradient :id="`${uid}-gold`" x1="8" y1="6" x2="40" y2="42" gradientUnits="userSpaceOnUse">
        <stop offset="0" stop-color="#f1dcaa" />
        <stop offset="0.55" stop-color="#c9a96b" />
        <stop offset="1" stop-color="#9c7a40" />
      </linearGradient>
    </defs>

    <!-- 底座：深海军蓝圆角方块 + 1px 内描边 -->
    <template v-if="variant === 'tile'">
      <rect x="0.5" y="0.5" width="47" height="47" rx="12" :fill="`url(#${uid}-tile)`" />
      <rect x="1" y="1" width="46" height="46" rx="11.5" fill="none" stroke="rgba(241,220,170,0.22)" />
    </template>

    <!-- 外圆内方：古钱币意象，寓意稳健守正 -->
    <circle cx="24" cy="24" r="14.5" fill="none" :stroke="`url(#${uid}-gold)`" stroke-width="1.8" />
    <circle cx="24" cy="24" r="11.2" fill="none" :stroke="`url(#${uid}-gold)`" stroke-width="0.8" opacity="0.55" />
    <rect
      x="18.6"
      y="18.6"
      width="10.8"
      height="10.8"
      rx="1.2"
      fill="none"
      :stroke="`url(#${uid}-gold)`"
      stroke-width="1.8"
      transform="rotate(45 24 24)"
    />
    <!-- 四向刻度：客户全生命周期闭环 -->
    <g :stroke="`url(#${uid}-gold)`" stroke-width="1.6" stroke-linecap="round">
      <line x1="24" y1="6.5" x2="24" y2="9" />
      <line x1="24" y1="39" x2="24" y2="41.5" />
      <line x1="6.5" y1="24" x2="9" y2="24" />
      <line x1="39" y1="24" x2="41.5" y2="24" />
    </g>
    <circle cx="24" cy="24" r="1.6" :fill="`url(#${uid}-gold)`" />
  </svg>
</template>

<script setup>
import { useId } from 'vue';

defineProps({
  /** 像素尺寸 */
  size: { type: Number, default: 36 },
  /** tile：带深蓝底座；plain：仅金色线稿（适合深色背景） */
  variant: { type: String, default: 'tile' }
});

const uid = `bl-${useId().replace(/[^a-zA-Z0-9_-]/g, '')}`;
</script>

<style scoped>
.brand-logo {
  display: block;
  flex-shrink: 0;
}
</style>
