<template>
  <div class="login-page">
    <div class="login-panel">
      <div class="login-hero">
        <div class="hero-badge">BANK CRM · V1.0</div>
        <h1>某银行客户关系管理系统</h1>
        <p>聚焦高价值客群分层、营销商机闭环、管户数据隔离与流失预警挽留的一体化金融客户运营平台。</p>
        <ul class="hero-points">
          <li>营销机会专人指派与开发计划自动转正建档</li>
          <li>五级银行客群档案与历史金融业务往来追踪</li>
          <li>超期未交易客户自动预警与暂缓 / 确认挽留闭环</li>
          <li>管理员 / 销售经理 / 客户经理三级权限与管户隔离</li>
        </ul>
      </div>

      <div class="login-form-box">
        <h2>员工安全登录</h2>
        <p class="form-sub">请使用行内员工账号登录系统</p>

        <a-form layout="vertical" :model="form" @finish="handleLogin">
          <a-form-item label="员工账号" name="username" :rules="[{ required: true, message: '请输入账号' }]">
            <a-input v-model:value="form.username" size="large" placeholder="请输入用户名" />
          </a-form-item>
          <a-form-item label="登录密码" name="password" :rules="[{ required: true, message: '请输入密码' }]">
            <a-input-password v-model:value="form.password" size="large" placeholder="请输入密码" />
          </a-form-item>
          <a-button type="primary" html-type="submit" size="large" block :loading="submitting">
            立即登录
          </a-button>
        </a-form>

        <div class="demo-accounts">
          <div class="demo-title">答辩演示账号一键填充（统一密码 123456）</div>
          <div class="demo-grid">
            <a-button size="small" @click="fill('admin')">管理员 (admin)</a-button>
            <a-button size="small" @click="fill('sales_mgr')">销售经理 (sales_mgr)</a-button>
            <a-button size="small" @click="fill('rm_wang')">客户经理·王芳</a-button>
            <a-button size="small" @click="fill('rm_chen')">客户经理·陈浩</a-button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { message } from 'ant-design-vue';
import { useAuthStore } from '@/stores/auth';

const router = useRouter();
const auth = useAuthStore();
const submitting = ref(false);
const form = reactive({ username: 'admin', password: '' });

function fill(username) {
  form.username = username;
  form.password = '123456';
}

async function handleLogin() {
  submitting.value = true;
  try {
    await auth.login({ username: form.username.trim(), password: form.password });
    message.success(`欢迎回来，${auth.user?.realName}`);
    router.push('/dashboard');
  } finally {
    submitting.value = false;
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: radial-gradient(circle at top left, #1c3f7a 0%, #0b1f3a 55%, #071324 100%);
  padding: 24px;
}
.login-panel {
  width: 920px;
  max-width: 100%;
  display: grid;
  grid-template-columns: 1.1fr 0.9fr;
  border-radius: 18px;
  overflow: hidden;
  box-shadow: 0 24px 60px rgba(0, 0, 0, 0.35);
  background: #fff;
}
.login-hero {
  background: linear-gradient(155deg, #102a52 0%, #174693 100%);
  color: #fff;
  padding: 44px 38px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}
.hero-badge {
  display: inline-block;
  width: fit-content;
  font-size: 11px;
  letter-spacing: 1.4px;
  padding: 4px 10px;
  border-radius: 999px;
  background: rgba(200, 155, 60, 0.22);
  color: #f3d284;
  border: 1px solid rgba(200, 155, 60, 0.45);
  margin-bottom: 18px;
}
.login-hero h1 {
  color: #fff;
  font-size: 26px;
  margin: 0 0 12px;
}
.login-hero p {
  color: rgba(255, 255, 255, 0.8);
  line-height: 1.6;
  margin: 0 0 24px;
}
.hero-points {
  padding-left: 18px;
  margin: 0;
  color: rgba(255, 255, 255, 0.88);
  line-height: 2;
  font-size: 13px;
}
.login-form-box {
  padding: 44px 36px;
}
.login-form-box h2 {
  margin: 0 0 6px;
  font-size: 22px;
}
.form-sub {
  color: var(--bank-text-sub);
  margin: 0 0 24px;
  font-size: 13px;
}
.demo-accounts {
  margin-top: 24px;
  padding-top: 16px;
  border-top: 1px dashed var(--bank-border);
}
.demo-title {
  font-size: 12px;
  color: var(--bank-text-sub);
  margin-bottom: 10px;
}
.demo-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}
@media (max-width: 780px) {
  .login-panel {
    grid-template-columns: 1fr;
  }
  .login-hero {
    display: none;
  }
}
</style>
