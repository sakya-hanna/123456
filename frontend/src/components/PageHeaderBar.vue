<template>
  <div class="page-header-bar" :class="{ 'is-compact': compact }">
    <div class="phb-main">
      <div class="phb-title-row">
        <span v-if="$slots.icon" class="phb-icon"><slot name="icon" /></span>
        <h2 class="phb-title">{{ title }}</h2>
        <slot name="tags" />
      </div>
      <p v-if="subtitle || $slots.subtitle" class="phb-subtitle">
        <slot name="subtitle">{{ subtitle }}</slot>
      </p>
      <div v-if="$slots.meta" class="phb-meta">
        <slot name="meta" />
      </div>
    </div>
    <div v-if="$slots.extra || $slots.actions" class="phb-actions">
      <slot name="extra" />
      <slot name="actions" />
    </div>
  </div>
</template>

<script setup>
/**
 * PageHeaderBar 统一业务页头
 * 插槽：
 *   icon     标题前图标（可选）
 *   tags     标题右侧标签（如 StatusBadge / a-tag）
 *   subtitle 副标题（亦可用 subtitle prop）
 *   meta     统计提示行，例如「共 128 条 · 预警 12 户」
 *   extra / actions 右侧主操作按钮区
 * 示例：
 *   <PageHeaderBar title="营销机会管理" subtitle="录入、指派与跟进商机">
 *     <template #meta>共 <b class="num">{{ total }}</b> 条机会</template>
 *     <template #actions><a-button type="primary">新建机会</a-button></template>
 *   </PageHeaderBar>
 */
defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
  /** 紧凑模式：去掉底部分隔线与下边距，适合嵌入卡片内部 */
  compact: { type: Boolean, default: false }
});
</script>

<style scoped>
.page-header-bar {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding-bottom: 16px;
  margin-bottom: 18px;
  border-bottom: 1px solid var(--bank-divider);
}
.page-header-bar.is-compact {
  padding-bottom: 0;
  margin-bottom: 14px;
  border-bottom: none;
}
.phb-main {
  min-width: 0;
  flex: 1 1 320px;
}
.phb-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.phb-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border-radius: 8px;
  background: var(--bank-primary-soft);
  color: var(--bank-primary);
  font-size: 15px;
  border: 1px solid #dde5f0;
}
.phb-title {
  position: relative;
  margin: 0;
  font-size: 18px;
  font-weight: 600;
  line-height: 1.4;
  color: var(--bank-text-main);
  letter-spacing: 0.01em;
}
.phb-subtitle {
  margin: 4px 0 0;
  font-size: 13px;
  line-height: 1.6;
  color: var(--bank-text-sub);
}
.phb-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 16px;
  margin-top: 8px;
  font-size: 12px;
  color: var(--bank-text-weak);
  font-variant-numeric: tabular-nums;
}
.phb-meta :deep(b),
.phb-meta :deep(strong) {
  color: var(--bank-text-main);
  font-weight: 600;
  font-family: var(--bank-font-num);
}
.phb-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
</style>
