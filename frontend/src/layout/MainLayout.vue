<template>
  <a-layout class="crm-layout">
    <!-- ================= 左侧导航 ================= -->
    <a-layout-sider
      v-model:collapsed="collapsed"
      :trigger="null"
      collapsible
      :width="240"
      :collapsed-width="72"
      breakpoint="lg"
      class="crm-sider"
    >
      <div class="sider-inner">
        <div class="brand-box" :class="{ 'is-collapsed': collapsed }">
          <BrandLogo :size="36" />
          <transition name="brand-fade">
            <div v-if="!collapsed" class="brand-text">
              <div class="brand-title">银行客户关系管理</div>
              <div class="brand-sub">BANK&nbsp;CRM&nbsp;·&nbsp;CONSOLE</div>
            </div>
          </transition>
        </div>

        <a-config-provider :theme="menuTheme">
          <a-menu
            class="crm-menu"
            theme="dark"
            mode="inline"
            :selected-keys="[route.path]"
            :open-keys="openKeys"
            @openChange="handleOpenChange"
            @click="handleMenuClick"
          >
            <a-menu-item-group v-if="auth.hasPerm('dashboard:view')" key="g-overview" title="经营总览">
              <a-menu-item key="/dashboard">
                <template #icon><DashboardOutlined /></template>
                <span>经营数据看板</span>
              </a-menu-item>
            </a-menu-item-group>

            <a-menu-item-group v-if="showMarketing || showCustomer" key="g-business" title="业务运营">
              <a-sub-menu v-if="showMarketing" key="marketing">
                <template #icon><FundProjectionScreenOutlined /></template>
                <template #title>营销管理</template>
                <a-menu-item v-if="auth.hasPerm('marketing:chance:view')" key="/marketing/chances">营销机会管理</a-menu-item>
                <a-menu-item v-if="auth.hasPerm('marketing:plan:manage')" key="/marketing/plans">客户开发计划</a-menu-item>
              </a-sub-menu>

              <a-sub-menu v-if="showCustomer" key="customer">
                <template #icon><TeamOutlined /></template>
                <template #title>客户管理</template>
                <a-menu-item v-if="auth.hasPerm('customer:info:manage')" key="/customer/list">客户信息管理</a-menu-item>
                <a-menu-item v-if="auth.hasPerm('churn:manage:view')" key="/customer/churn">客户流失管理</a-menu-item>
              </a-sub-menu>
            </a-menu-item-group>

            <a-menu-item-group v-if="showSystem" key="g-system" title="系统治理">
              <a-sub-menu key="system">
                <template #icon><SafetyCertificateOutlined /></template>
                <template #title>权限与审计</template>
                <a-menu-item v-if="auth.hasPerm('system:user')" key="/system/users">员工账号管理</a-menu-item>
                <a-menu-item v-if="auth.hasPerm('system:role')" key="/system/roles">角色权限配置</a-menu-item>
                <a-menu-item v-if="auth.hasPerm('system:log')" key="/system/logs">操作审计日志</a-menu-item>
              </a-sub-menu>
            </a-menu-item-group>
          </a-menu>
        </a-config-provider>

        <div class="sider-footer" :class="{ 'is-collapsed': collapsed }">
          <div v-if="!collapsed" class="compliance-card">
            <div class="compliance-title">
              <SafetyOutlined />
              <span>安全合规运行中</span>
            </div>
            <div class="compliance-desc">关键业务操作全程审计留痕 · 客户敏感信息脱敏展示</div>
          </div>
          <a-tooltip v-else placement="right" title="安全合规运行中：关键操作全程审计留痕">
            <span class="compliance-dot"><SafetyOutlined /></span>
          </a-tooltip>
        </div>
      </div>
    </a-layout-sider>

    <!-- ================= 右侧主区 ================= -->
    <a-layout class="crm-main">
      <a-layout-header class="crm-header">
        <div class="header-left">
          <button
            type="button"
            class="collapse-btn"
            :aria-label="collapsed ? '展开导航' : '收起导航'"
            @click="collapsed = !collapsed"
          >
            <MenuUnfoldOutlined v-if="collapsed" />
            <MenuFoldOutlined v-else />
          </button>
          <div class="title-stack">
            <a-breadcrumb class="crm-breadcrumb" separator="/">
              <a-breadcrumb-item>
                <HomeOutlined />
                <span class="crumb-text">工作台</span>
              </a-breadcrumb-item>
              <a-breadcrumb-item v-if="sectionTitle">{{ sectionTitle }}</a-breadcrumb-item>
              <a-breadcrumb-item>{{ pageTitle }}</a-breadcrumb-item>
            </a-breadcrumb>
            <h1 class="page-heading">{{ pageTitle }}</h1>
          </div>
        </div>

        <div class="header-right">
          <a-tooltip placement="bottomRight" :overlay-style="{ maxWidth: '320px' }">
            <template #title>
              <div class="scope-tip">
                <div class="scope-tip-title">{{ scopeInfo.tipTitle }}</div>
                <div class="scope-tip-desc">{{ scopeInfo.tipDesc }}</div>
              </div>
            </template>
            <span class="scope-pill" :class="auth.isAllScope ? 'is-all' : 'is-self'">
              <GlobalOutlined v-if="auth.isAllScope" />
              <LockOutlined v-else />
              <span class="scope-label">数据范围</span>
              <span class="scope-value">{{ scopeInfo.label }}</span>
            </span>
          </a-tooltip>

          <span class="header-divider" aria-hidden="true" />

          <span class="branch-pill" :title="branchName">
            <BankOutlined />
            <span class="branch-text">{{ branchName }}</span>
          </span>

          <a-dropdown v-model:open="userMenuOpen" placement="bottomRight" :trigger="['click']">
            <button type="button" class="user-trigger">
              <span class="user-avatar">{{ userInitial }}</span>
              <span class="user-meta">
                <span class="user-name">{{ auth.user?.realName || '未登录' }}</span>
                <span class="user-role">{{ auth.user?.roleName || '—' }}</span>
              </span>
              <DownOutlined class="user-caret" />
            </button>
            <template #overlay>
              <div class="user-dropdown">
                <div class="ud-head">
                  <span class="user-avatar is-lg">{{ userInitial }}</span>
                  <div class="ud-info">
                    <div class="ud-name">
                      {{ auth.user?.realName }}
                      <span class="ud-role">{{ auth.user?.roleName }}</span>
                    </div>
                    <div class="ud-sub">工号账号：{{ auth.user?.username || '—' }}</div>
                    <div class="ud-sub">所属机构：{{ branchName }}</div>
                  </div>
                </div>
                <div class="ud-actions" role="menu">
                  <button type="button" class="ud-action" role="menuitem" @click="openPwdModal">
                    <KeyOutlined />
                    <span>修改登录密码</span>
                  </button>
                  <span class="ud-sep" aria-hidden="true" />
                  <button type="button" class="ud-action is-danger" role="menuitem" @click="handleLogout">
                    <LogoutOutlined />
                    <span>安全退出</span>
                  </button>
                </div>
              </div>
            </template>
          </a-dropdown>
        </div>
      </a-layout-header>

      <a-layout-content class="crm-content">
        <router-view v-slot="{ Component, route: viewRoute }">
          <transition name="page-fade" mode="out-in">
            <div :key="viewRoute.path" class="route-view">
              <component :is="Component" />
            </div>
          </transition>
        </router-view>
      </a-layout-content>

      <footer class="crm-footer">
        <span>© {{ year }} 某银行 · 客户关系管理系统</span>
        <span class="footer-dot" aria-hidden="true" />
        <span>内部系统 · 仅限授权员工访问</span>
      </footer>
    </a-layout>

    <!-- ================= 修改密码弹窗 ================= -->
    <a-modal
      v-model:open="pwdModalOpen"
      :width="440"
      :confirm-loading="pwdSaving"
      ok-text="确认修改"
      cancel-text="取消"
      :mask-closable="false"
      destroy-on-close
      @ok="submitChangePassword"
      @cancel="resetPwdForm"
    >
      <template #title>
        <div class="pwd-title">
          <span class="pwd-title-icon"><KeyOutlined /></span>
          <div>
            <div class="pwd-title-main">修改登录密码</div>
            <div class="pwd-title-sub">修改成功后需使用新密码重新登录</div>
          </div>
        </div>
      </template>

      <a-form ref="pwdFormRef" layout="vertical" :model="pwdForm" :rules="pwdRules" class="pwd-form">
        <a-form-item label="原密码" name="oldPassword">
          <a-input-password v-model:value="pwdForm.oldPassword" placeholder="请输入当前登录密码" autocomplete="current-password" />
        </a-form-item>
        <a-form-item label="新密码" name="newPassword">
          <a-input-password v-model:value="pwdForm.newPassword" placeholder="至少 6 位，建议字母 + 数字组合" autocomplete="new-password" />
          <div class="pwd-strength" :class="`lv-${pwdStrength.level}`">
            <span class="bar" /><span class="bar" /><span class="bar" />
            <span class="pwd-strength-text">{{ pwdStrength.text }}</span>
          </div>
        </a-form-item>
        <a-form-item label="确认新密码" name="confirmPassword">
          <a-input-password v-model:value="pwdForm.confirmPassword" placeholder="请再次输入新密码" autocomplete="new-password" />
        </a-form-item>
      </a-form>
      <div class="pwd-note">
        <SafetyOutlined />
        <span>密码以 BCrypt 加密存储，系统管理员亦无法查看明文。</span>
      </div>
    </a-modal>
  </a-layout>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { message } from 'ant-design-vue';
import {
  BankOutlined,
  DashboardOutlined,
  DownOutlined,
  FundProjectionScreenOutlined,
  GlobalOutlined,
  HomeOutlined,
  KeyOutlined,
  LockOutlined,
  LogoutOutlined,
  MenuFoldOutlined,
  MenuUnfoldOutlined,
  SafetyCertificateOutlined,
  SafetyOutlined,
  TeamOutlined
} from '@ant-design/icons-vue';
import { useAuthStore } from '@/stores/auth';
import { authApi } from '@/api/auth';
import BrandLogo from '@/components/BrandLogo.vue';

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();

const year = new Date().getFullYear();

/* ---------------- 侧边导航 ---------------- */
const menuTheme = {
  components: {
    Menu: {
      colorItemBg: 'transparent',
      colorSubItemBg: 'transparent',
      menuSubMenuBg: '#0d2142',
      colorItemText: 'rgba(214, 223, 236, 0.70)',
      colorItemTextHover: '#ffffff',
      colorItemTextSelected: '#f3e2bb',
      colorItemBgSelected: 'rgba(201, 169, 107, 0.14)',
      colorItemBgHover: 'rgba(255, 255, 255, 0.05)',
      colorGroupTitle: 'rgba(214, 223, 236, 0.36)',
      itemMarginInline: 10,
      radiusItem: 8,
      radiusSubMenuItem: 6,
      fontSize: 14
    }
  }
};

const showMarketing = computed(() => auth.hasPerm('marketing:chance:view') || auth.hasPerm('marketing:plan:manage'));
const showCustomer = computed(() => auth.hasPerm('customer:info:manage') || auth.hasPerm('churn:manage:view'));
const showSystem = computed(
  () => auth.hasPerm('system:user') || auth.hasPerm('system:role') || auth.hasPerm('system:log')
);

const collapsed = ref(false);
const DEFAULT_OPEN = ['marketing', 'customer', 'system'];
const openKeys = ref([...DEFAULT_OPEN]);
let cachedOpenKeys = [...DEFAULT_OPEN];

watch(collapsed, (val) => {
  if (val) {
    cachedOpenKeys = [...openKeys.value];
    openKeys.value = [];
  } else {
    openKeys.value = cachedOpenKeys.length ? cachedOpenKeys : [...DEFAULT_OPEN];
  }
});

function handleOpenChange(keys) {
  openKeys.value = keys;
}

function handleMenuClick({ key }) {
  if (typeof key === 'string' && key.startsWith('/') && key !== route.path) {
    router.push(key);
  }
}

/* ---------------- 顶栏信息 ---------------- */
const SECTION_MAP = {
  dashboard: '经营总览',
  marketing: '营销管理',
  customer: '客户管理',
  system: '权限与审计'
};

const pageTitle = computed(() => route.meta?.title || '工作台');
const sectionTitle = computed(() => {
  const seg = route.path.split('/').filter(Boolean)[0];
  return SECTION_MAP[seg] || '';
});

const branchName = computed(() => auth.user?.branchName || '总行营业部');
const userInitial = computed(() => (auth.user?.realName || auth.user?.username || 'U').slice(0, 1).toUpperCase());

const scopeInfo = computed(() =>
  auth.isAllScope
    ? {
        label: '全行视图',
        tipTitle: '数据权限：ALL · 全行视图',
        tipDesc: '当前角色可查看全行全部营销机会、开发计划、客户档案与流失记录，适用于管理员与销售经理统筹指派。'
      }
    : {
        label: '管户隔离',
        tipTitle: '数据权限：SELF · 管户隔离',
        tipDesc:
          '仅可查看本人创建 / 被指派的营销机会，以及本人管户名下的客户与流失预警。后端查询强制过滤，篡改参数亦无法越权访问。'
      }
);

/* ---------------- 修改密码 ---------------- */
const pwdModalOpen = ref(false);
const pwdSaving = ref(false);
const pwdFormRef = ref();
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' });

const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, message: '新密码至少 6 位', trigger: 'blur' },
    {
      validator: (_rule, value) =>
        value && value === pwdForm.oldPassword ? Promise.reject('新密码不能与原密码相同') : Promise.resolve(),
      trigger: 'blur'
    }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (_rule, value) =>
        value && value !== pwdForm.newPassword ? Promise.reject('两次输入的新密码不一致') : Promise.resolve(),
      trigger: 'blur'
    }
  ]
};

const pwdStrength = computed(() => {
  const v = pwdForm.newPassword || '';
  if (!v) return { level: 0, text: '密码强度' };
  let score = 0;
  if (v.length >= 8) score += 1;
  if (/[a-zA-Z]/.test(v) && /\d/.test(v)) score += 1;
  if (/[^a-zA-Z0-9]/.test(v) || v.length >= 12) score += 1;
  if (v.length < 6) return { level: 1, text: '强度：弱（不足 6 位）' };
  const level = Math.max(1, score);
  return { level, text: ['', '强度：弱', '强度：中', '强度：强'][level] };
});

const userMenuOpen = ref(false);

function openPwdModal() {
  userMenuOpen.value = false;
  pwdModalOpen.value = true;
}

function resetPwdForm() {
  pwdForm.oldPassword = '';
  pwdForm.newPassword = '';
  pwdForm.confirmPassword = '';
  pwdFormRef.value?.clearValidate?.();
}

async function submitChangePassword() {
  try {
    await pwdFormRef.value?.validate();
  } catch {
    return;
  }
  pwdSaving.value = true;
  try {
    await authApi.changePassword({ oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword });
    message.success('密码修改成功，请使用新密码重新登录');
    pwdModalOpen.value = false;
    resetPwdForm();
    handleLogout();
  } finally {
    pwdSaving.value = false;
  }
}

function handleLogout() {
  userMenuOpen.value = false;
  auth.logout();
  router.push('/login');
}
</script>

<style scoped>
/* ================= 整体 ================= */
.crm-layout {
  min-height: 100vh;
  background: var(--bank-bg);
}

/* ================= 侧边栏 ================= */
.crm-sider {
  position: sticky !important;
  top: 0;
  height: 100vh;
  z-index: 20;
  background: linear-gradient(180deg, #0c2140 0%, var(--bank-navy-900) 46%, var(--bank-navy-950) 100%) !important;
  box-shadow: 1px 0 0 rgba(255, 255, 255, 0.04), 4px 0 24px rgba(7, 15, 31, 0.12);
}
.crm-sider::after {
  /* 右侧 1px 香槟金微光描边 */
  content: '';
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  width: 1px;
  background: linear-gradient(180deg, rgba(217, 192, 143, 0.28), rgba(217, 192, 143, 0) 60%);
  pointer-events: none;
}
.sider-inner {
  height: 100%;
  display: flex;
  flex-direction: column;
}

.brand-box {
  height: 64px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 18px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
  overflow: hidden;
  white-space: nowrap;
}
.brand-box.is-collapsed {
  padding: 0;
  justify-content: center;
}
.brand-title {
  color: #f6f1e4;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.06em;
  line-height: 1.3;
}
.brand-sub {
  margin-top: 2px;
  color: rgba(217, 192, 143, 0.72);
  font-size: 10px;
  letter-spacing: 0.18em;
  font-weight: 500;
}
.brand-fade-enter-active {
  transition: opacity 0.25s var(--bank-ease) 0.08s;
}
.brand-fade-enter-from {
  opacity: 0;
}

/* ---- 菜单 ---- */
.crm-menu {
  flex: 1;
  min-height: 0;
  overflow-x: hidden;
  overflow-y: auto;
  padding: 8px 0 12px;
  background: transparent !important;
  border-inline-end: none !important;
}
.crm-menu :deep(.ant-menu-item-group-title) {
  padding: 16px 24px 6px;
  font-size: 11px;
  letter-spacing: 0.16em;
  transition: all 0.2s var(--bank-ease);
}
.crm-menu :deep(.ant-menu-item-group:first-child .ant-menu-item-group-title) {
  padding-top: 8px;
}
.crm-menu :deep(.ant-menu-item),
.crm-menu :deep(.ant-menu-submenu-title) {
  height: 42px;
  line-height: 42px;
}
.crm-menu :deep(.ant-menu-sub .ant-menu-item) {
  height: 38px;
  line-height: 38px;
  font-size: 13px;
}
.crm-menu :deep(.ant-menu-item-selected) {
  font-weight: 500;
  box-shadow: inset 2px 0 0 var(--bank-gold-light);
}
.crm-menu :deep(.ant-menu-submenu-selected > .ant-menu-submenu-title) {
  color: #e9d6aa;
}
.crm-menu :deep(.ant-menu-item .anticon),
.crm-menu :deep(.ant-menu-submenu-title .anticon) {
  font-size: 15px;
}
.crm-sider.ant-layout-sider-collapsed .crm-menu :deep(.ant-menu-item-group-title) {
  height: 1px;
  padding: 0;
  margin: 10px 18px;
  overflow: hidden;
  font-size: 0;
  background: rgba(255, 255, 255, 0.08);
}

/* ---- 侧栏底部合规卡 ---- */
.sider-footer {
  flex-shrink: 0;
  padding: 12px 14px 16px;
}
.sider-footer.is-collapsed {
  display: flex;
  justify-content: center;
}
.compliance-card {
  padding: 12px 14px;
  border-radius: 10px;
  background: linear-gradient(135deg, rgba(217, 192, 143, 0.1), rgba(255, 255, 255, 0.02));
  border: 1px solid rgba(217, 192, 143, 0.18);
}
.compliance-title {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #ead7ad;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.04em;
}
.compliance-title::after {
  content: '';
  width: 6px;
  height: 6px;
  margin-left: auto;
  border-radius: 50%;
  background: #4fb28b;
  box-shadow: 0 0 0 3px rgba(79, 178, 139, 0.18);
}
.compliance-desc {
  margin-top: 6px;
  color: rgba(214, 223, 236, 0.5);
  font-size: 11px;
  line-height: 1.6;
}
.compliance-dot {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  border-radius: 9px;
  color: #ead7ad;
  background: rgba(217, 192, 143, 0.1);
  border: 1px solid rgba(217, 192, 143, 0.18);
}

/* ================= 顶栏 ================= */
.crm-main {
  min-width: 0;
  background: var(--bank-bg);
}
.crm-header {
  position: sticky;
  top: 0;
  z-index: 10;
  height: 64px;
  padding: 0 24px 0 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  line-height: normal;
  background: rgba(255, 255, 255, 0.9);
  backdrop-filter: saturate(160%) blur(10px);
  border-bottom: 1px solid var(--bank-border);
}
.header-left,
.header-right {
  display: flex;
  align-items: center;
  min-width: 0;
}
.header-left {
  gap: 12px;
}
.header-right {
  gap: 12px;
  flex-shrink: 0;
}

.collapse-btn {
  width: 34px;
  height: 34px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 1px solid transparent;
  border-radius: 8px;
  background: transparent;
  color: var(--bank-text-sub);
  font-size: 16px;
  cursor: pointer;
  transition: all 0.18s var(--bank-ease);
}
.collapse-btn:hover {
  background: var(--bank-fill);
  border-color: var(--bank-border);
  color: var(--bank-primary);
}
.collapse-btn:focus-visible,
.user-trigger:focus-visible {
  outline: 2px solid rgba(29, 62, 115, 0.35);
  outline-offset: 2px;
}

.title-stack {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.crm-breadcrumb {
  font-size: 12px;
  line-height: 1.4;
}
.crm-breadcrumb :deep(.ant-breadcrumb-link),
.crm-breadcrumb :deep(.ant-breadcrumb-separator) {
  color: var(--bank-text-weak);
}
.crm-breadcrumb :deep(li:last-child .ant-breadcrumb-link) {
  color: var(--bank-text-sub);
}
.crumb-text {
  margin-left: 4px;
}
.page-heading {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
  line-height: 1.3;
  color: var(--bank-text-main);
  letter-spacing: 0.02em;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* ---- 数据范围胶囊 ---- */
.scope-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  font-size: 12px;
  cursor: help;
  border: 1px solid;
  transition: box-shadow 0.18s var(--bank-ease);
  white-space: nowrap;
}
.scope-pill:hover {
  box-shadow: 0 2px 10px rgba(11, 31, 58, 0.08);
}
.scope-pill.is-all {
  color: var(--bank-primary);
  background: var(--bank-primary-soft);
  border-color: #d3deee;
}
.scope-pill.is-self {
  color: var(--bank-gold-deep);
  background: var(--bank-gold-pale);
  border-color: #e8d9b8;
}
.scope-label {
  opacity: 0.72;
}
.scope-value {
  font-weight: 600;
}
.scope-tip-title {
  font-weight: 600;
  color: #ead7ad;
  margin-bottom: 4px;
}
.scope-tip-desc {
  color: rgba(244, 246, 250, 0.82);
}

.header-divider {
  width: 1px;
  height: 20px;
  background: var(--bank-border);
}

.branch-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 200px;
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  font-size: 12px;
  color: var(--bank-text-sub);
  background: var(--bank-fill);
  border: 1px solid var(--bank-border);
}
.branch-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* ---- 用户触发器 ---- */
.user-trigger {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  height: 44px;
  padding: 0 10px 0 6px;
  border: 1px solid transparent;
  border-radius: 10px;
  background: transparent;
  cursor: pointer;
  font: inherit;
  color: inherit;
  transition: all 0.18s var(--bank-ease);
}
.user-trigger:hover {
  background: var(--bank-fill);
  border-color: var(--bank-border);
}
.user-avatar {
  width: 32px;
  height: 32px;
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  font-size: 14px;
  font-weight: 600;
  color: var(--bank-navy);
  background: linear-gradient(135deg, #f1dfb4 0%, #c9a96b 100%);
  box-shadow: 0 0 0 2px #fff, 0 0 0 3px rgba(184, 151, 90, 0.35);
}
.user-avatar.is-lg {
  width: 42px;
  height: 42px;
  font-size: 17px;
}
.user-meta {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  line-height: 1.25;
}
.user-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--bank-text-main);
}
.user-role {
  font-size: 11px;
  color: var(--bank-text-weak);
}
.user-caret {
  font-size: 10px;
  color: var(--bank-text-weak);
}

.user-dropdown {
  width: 268px;
  background: #fff;
  border: 1px solid var(--bank-border);
  border-radius: 12px;
  box-shadow: var(--bank-shadow-md);
  overflow: hidden;
}
.ud-head {
  display: flex;
  gap: 12px;
  padding: 16px;
  background: linear-gradient(135deg, #0f2648 0%, #0a1a33 100%);
  position: relative;
}
.ud-head::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 1px;
  background: linear-gradient(90deg, rgba(217, 192, 143, 0), rgba(217, 192, 143, 0.6), rgba(217, 192, 143, 0));
}
.ud-head .user-avatar {
  box-shadow: 0 0 0 2px rgba(255, 255, 255, 0.14);
}
.ud-info {
  min-width: 0;
}
.ud-name {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #fff;
  font-size: 15px;
  font-weight: 600;
}
.ud-role {
  padding: 1px 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 500;
  color: #ead7ad;
  background: rgba(217, 192, 143, 0.14);
  border: 1px solid rgba(217, 192, 143, 0.3);
}
.ud-sub {
  margin-top: 3px;
  font-size: 12px;
  color: rgba(214, 223, 236, 0.66);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.ud-actions {
  display: flex;
  flex-direction: column;
  padding: 6px;
}
.ud-action {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  height: 38px;
  padding: 0 12px;
  border: none;
  border-radius: 8px;
  background: transparent;
  font: inherit;
  font-size: 13px;
  color: var(--bank-text-main);
  text-align: left;
  cursor: pointer;
  transition: background 0.16s var(--bank-ease);
}
.ud-action:hover,
.ud-action:focus-visible {
  outline: none;
  background: var(--bank-fill);
}
.ud-action .anticon {
  color: var(--bank-text-sub);
}
.ud-action.is-danger,
.ud-action.is-danger .anticon {
  color: var(--bank-danger);
}
.ud-action.is-danger:hover {
  background: var(--bank-danger-bg);
}
.ud-sep {
  height: 1px;
  margin: 4px 8px;
  background: var(--bank-divider);
}

/* ================= 内容区 ================= */
.crm-content {
  padding: 24px 28px 8px;
  min-height: calc(100vh - 64px - 48px);
}
.route-view {
  min-height: 100%;
}

.crm-footer {
  height: 48px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  font-size: 12px;
  color: var(--bank-text-weak);
  letter-spacing: 0.02em;
}
.footer-dot {
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: var(--bank-gold);
}

/* ================= 修改密码 ================= */
.pwd-title {
  display: flex;
  align-items: center;
  gap: 12px;
}
.pwd-title-icon {
  width: 36px;
  height: 36px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  color: var(--bank-gold-deep);
  background: var(--bank-gold-pale);
  border: 1px solid #ecdfc3;
  font-size: 16px;
}
.pwd-title-main {
  font-size: 16px;
  font-weight: 600;
  line-height: 1.3;
}
.pwd-title-sub {
  margin-top: 2px;
  font-size: 12px;
  font-weight: 400;
  color: var(--bank-text-weak);
}
.pwd-form {
  padding-top: 4px;
}
.pwd-strength {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 8px;
}
.pwd-strength .bar {
  width: 40px;
  height: 4px;
  border-radius: 2px;
  background: var(--bank-divider);
  transition: background 0.2s var(--bank-ease);
}
.pwd-strength-text {
  margin-left: 8px;
  font-size: 12px;
  color: var(--bank-text-weak);
}
.pwd-strength.lv-1 .bar:nth-child(1) {
  background: var(--bank-danger);
}
.pwd-strength.lv-2 .bar:nth-child(-n + 2) {
  background: var(--bank-warning);
}
.pwd-strength.lv-3 .bar {
  background: var(--bank-success);
}
.pwd-note {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0 0 8px;
  padding: 10px 12px;
  border-radius: 8px;
  font-size: 12px;
  color: var(--bank-text-sub);
  background: var(--bank-fill);
  border: 1px solid var(--bank-divider);
}

/* ================= 响应式 ================= */
@media (max-width: 1200px) {
  .branch-pill,
  .header-divider {
    display: none;
  }
}
@media (max-width: 768px) {
  .crm-content {
    padding: 16px 14px 8px;
  }
  .crm-header {
    padding: 0 12px 0 8px;
  }
  .user-meta,
  .user-caret,
  .scope-label,
  .crm-breadcrumb {
    display: none;
  }
}
</style>
