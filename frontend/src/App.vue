<template>
  <a-config-provider :locale="zhCN" :theme="antdTheme">
    <router-view />
  </a-config-provider>
</template>

<script setup>
import zhCN from 'ant-design-vue/es/locale/zh_CN';

/**
 * Bank CRM 全局 Ant Design Vue 4 主题 Token
 * 午夜海军蓝为交互主色、香槟金为点缀、低饱和风险语义色，配合 theme.css 中的 CSS 变量同源取值。
 */
const antdTheme = {
  token: {
    colorPrimary: '#1d3e73',
    colorInfo: '#3a6ea5',
    colorSuccess: '#1f8a65',
    colorWarning: '#c4841d',
    colorError: '#c8553d',
    colorLink: '#1f4f8f',
    colorLinkHover: '#3360a0',
    colorText: '#14213a',
    colorTextSecondary: '#5a6880',
    colorTextTertiary: '#8a96a8',
    colorTextQuaternary: '#b3bccb',
    colorBorder: '#d9e0e9',
    colorBorderSecondary: '#e8ecf2',
    colorBgLayout: '#f3f5f8',
    colorBgContainer: '#ffffff',
    colorFillAlter: '#f7f9fb',
    colorSplit: '#edf0f4',
    controlItemBgActive: '#eef2f8',
    controlItemBgHover: '#f3f6fa',
    controlOutline: 'rgba(29, 62, 115, 0.12)',
    borderRadius: 6,
    borderRadiusLG: 10,
    borderRadiusSM: 4,
    fontSize: 14,
    fontFamily:
      '-apple-system, BlinkMacSystemFont, "Segoe UI", "PingFang SC", "Hiragino Sans GB", "Microsoft YaHei", "Noto Sans SC", "Helvetica Neue", Arial, sans-serif',
    boxShadow: '0 4px 16px rgba(11, 31, 58, 0.07), 0 1px 3px rgba(11, 31, 58, 0.05)',
    boxShadowSecondary: '0 6px 24px rgba(11, 31, 58, 0.10), 0 2px 6px rgba(11, 31, 58, 0.05)',
    motionDurationMid: '0.18s'
  },
  components: {
    Layout: {
      colorBgHeader: '#ffffff',
      colorBgBody: '#f3f5f8',
      colorBgTrigger: '#081629'
    },
    Button: {
      controlHeight: 34,
      fontWeight: 500
    },
    Input: { controlHeight: 34 },
    Select: { controlHeight: 34 },
    DatePicker: { controlHeight: 34 },
    InputNumber: { controlHeight: 34 },
    Card: { paddingLG: 20 },
    Tag: { borderRadiusSM: 4 },
    Modal: { borderRadiusLG: 14 }
  }
};
</script>
