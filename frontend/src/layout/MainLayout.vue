<template>
  <a-layout class="crm-layout">
    <a-layout-sider v-model:collapsed="collapsed" collapsible width="236" class="crm-sider">
      <div class="brand-box">
        <div class="brand-mark">B</div>
        <div v-if="!collapsed" class="brand-text">
          <div class="brand-title">银行 CRM 平台</div>
          <div class="brand-sub">Bank Customer Ops</div>
        </div>
      </div>

      <a-menu
        theme="dark"
        mode="inline"
        :selected-keys="[route.path]"
        :open-keys="openKeys"
        @openChange="(keys) => (openKeys = keys)"
        @click="({ key }) => router.push(key)"
      >
        <a-menu-item v-if="auth.hasPerm('dashboard:view')" key="/dashboard">
          <DashboardOutlined />
          <span>经营数据看板</span>
        </a-menu-item>

        <a-sub-menu v-if="auth.hasPerm('marketing:chance:view') || auth.hasPerm('marketing:plan:manage')" key="marketing">
          <template #icon><FundProjectionScreenOutlined /></template>
          <template #title>营销管理</template>
          <a-menu-item v-if="auth.hasPerm('marketing:chance:view')" key="/marketing/chances">营销机会管理</a-menu-item>
          <a-menu-item v-if="auth.hasPerm('marketing:plan:manage')" key="/marketing/plans">客户开发计划</a-menu-item>
        </a-sub-menu>

        <a-sub-menu v-if="auth.hasPerm('customer:info:manage') || auth.hasPerm('churn:manage:view')" key="customer">
          <template #icon><TeamOutlined /></template>
          <template #title>客户管理</template>
          <a-menu-item v-if="auth.hasPerm('customer:info:manage')" key="/customer/list">客户信息管理</a-menu-item>
          <a-menu-item v-if="auth.hasPerm('churn:manage:view')" key="/customer/churn">客户流失管理</a-menu-item>
        </a-sub-menu>

        <a-sub-menu
          v-if="auth.hasPerm('system:user') || auth.hasPerm('system:role') || auth.hasPerm('system:log')"
          key="system"
        >
          <template #icon><SafetyCertificateOutlined /></template>
          <template #title>权限与审计</template>
          <a-menu-item v-if="auth.hasPerm('system:user')" key="/system/users">员工账号管理</a-menu-item>
          <a-menu-item v-if="auth.hasPerm('system:role')" key="/system/roles">角色权限配置</a-menu-item>
          <a-menu-item v-if="auth.hasPerm('system:log')" key="/system/logs">操作审计日志</a-menu-item>
        </a-sub-menu>
      </a-menu>
    </a-layout-sider>

    <a-layout>
      <a-layout-header class="crm-header">
        <div class="header-left">
          <span class="page-heading">{{ route.meta.title || '工作台' }}</span>
          <a-tag :color="auth.isAllScope ? 'blue' : 'gold'" class="scope-tag">
            {{ auth.isAllScope ? '数据范围：全行视图' : '数据范围：管户隔离' }}
          </a-tag>
        </div>
        <div class="header-right">
          <span class="branch-pill">{{ auth.user?.branchName || '总行营业部' }}</span>
          <a-dropdown>
            <a-space class="user-trigger">
              <a-avatar :style="{ backgroundColor: '#1449a8' }">
                {{ (auth.user?.realName || 'U').slice(0, 1) }}
              </a-avatar>
              <div class="user-meta">
                <div class="user-name">{{ auth.user?.realName }}</div>
                <div class="user-role">{{ auth.user?.roleName }}</div>
              </div>
            </a-space>
            <template #overlay>
              <a-menu>
                <a-menu-item @click="pwdModalOpen = true">修改密码</a-menu-item>
                <a-menu-divider />
                <a-menu-item danger @click="handleLogout">退出登录</a-menu-item>
              </a-menu>
            </template>
          </a-dropdown>
        </div>
      </a-layout-header>

      <a-layout-content class="crm-content">
        <router-view />
      </a-layout-content>
    </a-layout>

    <a-modal
      v-model:open="pwdModalOpen"
      title="修改登录密码"
      :confirm-loading="pwdSaving"
      @ok="submitChangePassword"
    >
      <a-form layout="vertical" :model="pwdForm">
        <a-form-item label="原密码" required>
          <a-input-password v-model:value="pwdForm.oldPassword" placeholder="请输入原密码" />
        </a-form-item>
        <a-form-item label="新密码" required>
          <a-input-password v-model:value="pwdForm.newPassword" placeholder="至少 6 位新密码" />
        </a-form-item>
      </a-form>
    </a-modal>
  </a-layout>
</template>

<script setup>
import { reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { message } from 'ant-design-vue';
import {
  DashboardOutlined,
  FundProjectionScreenOutlined,
  SafetyCertificateOutlined,
  TeamOutlined
} from '@ant-design/icons-vue';
import { useAuthStore } from '@/stores/auth';
import { authApi } from '@/api/auth';

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();

const collapsed = ref(false);
const openKeys = ref(['marketing', 'customer', 'system']);
const pwdModalOpen = ref(false);
const pwdSaving = ref(false);
const pwdForm = reactive({ oldPassword: '', newPassword: '' });

async function submitChangePassword() {
  if (!pwdForm.oldPassword || !pwdForm.newPassword) {
    message.warning('请填写完整的原密码和新密码');
    return;
  }
  pwdSaving.value = true;
  try {
    await authApi.changePassword({ ...pwdForm });
    message.success('密码修改成功，请重新登录');
    pwdModalOpen.value = false;
    pwdForm.oldPassword = '';
    pwdForm.newPassword = '';
    handleLogout();
  } finally {
    pwdSaving.value = false;
  }
}

function handleLogout() {
  auth.logout();
  router.push('/login');
}
</script>

<style scoped>
.crm-layout {
  min-height: 100vh;
}
.crm-sider {
  background: var(--bank-navy) !important;
}
.brand-box {
  height: 64px;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 18px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}
.brand-mark {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: linear-gradient(135deg, #2b6be6, #c89b3c);
  color: #fff;
  font-weight: 700;
  font-size: 18px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.brand-title {
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  line-height: 1.2;
}
.brand-sub {
  color: rgba(255, 255, 255, 0.55);
  font-size: 11px;
}
.crm-header {
  background: #fff;
  padding: 0 24px;
  height: 64px;
  border-bottom: 1px solid var(--bank-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.header-left,
.header-right {
  display: flex;
  align-items: center;
  gap: 12px;
}
.page-heading {
  font-size: 17px;
  font-weight: 600;
  color: var(--bank-text-main);
}
.branch-pill {
  font-size: 12px;
  color: var(--bank-text-sub);
  background: #f0f4fa;
  padding: 4px 10px;
  border-radius: 999px;
}
.user-trigger {
  cursor: pointer;
}
.user-meta {
  line-height: 1.2;
}
.user-name {
  font-size: 13px;
  font-weight: 600;
}
.user-role {
  font-size: 11px;
  color: var(--bank-text-sub);
}
.crm-content {
  padding: 20px 24px;
}
</style>
