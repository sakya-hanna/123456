<template>
  <a-config-provider :locale="zhCN" :theme="antdTheme">
    <router-view />
  </a-config-provider>
</template>

<script setup>
import zhCN from 'ant-design-vue/es/locale/zh_CN';

const antdTheme = {
  token: {
    colorPrimary: '#1449a8',
    borderRadius: 8,
    colorBgLayout: '#f3f6fb'
  }
};
</script>
