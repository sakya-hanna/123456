import { createRouter, createWebHistory } from 'vue-router';
import { useAuthStore } from '@/stores/auth';
import MainLayout from '@/layout/MainLayout.vue';

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/LoginView.vue'),
    meta: { public: true, title: '登录' }
  },
  {
    path: '/',
    component: MainLayout,
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/DashboardView.vue'),
        meta: { title: '经营数据看板', permission: 'dashboard:view' }
      },
      {
        path: 'marketing/chances',
        name: 'SaleChances',
        component: () => import('@/views/marketing/SaleChanceView.vue'),
        meta: { title: '营销机会管理', permission: 'marketing:chance:view' }
      },
      {
        path: 'marketing/plans',
        name: 'DevPlans',
        component: () => import('@/views/marketing/DevPlanView.vue'),
        meta: { title: '客户开发计划', permission: 'marketing:plan:manage' }
      },
      {
        path: 'customer/list',
        name: 'CustomerList',
        component: () => import('@/views/customer/CustomerView.vue'),
        meta: { title: '客户信息管理', permission: 'customer:info:manage' }
      },
      {
        path: 'customer/churn',
        name: 'CustomerChurn',
        component: () => import('@/views/churn/ChurnView.vue'),
        meta: { title: '客户流失管理', permission: 'churn:manage:view' }
      },
      {
        path: 'system/users',
        name: 'SystemUsers',
        component: () => import('@/views/system/UsersView.vue'),
        meta: { title: '员工账号管理', permission: 'system:user' }
      },
      {
        path: 'system/roles',
        name: 'SystemRoles',
        component: () => import('@/views/system/RolesView.vue'),
        meta: { title: '角色权限配置', permission: 'system:role' }
      },
      {
        path: 'system/logs',
        name: 'SystemLogs',
        component: () => import('@/views/system/LogsView.vue'),
        meta: { title: '操作审计日志', permission: 'system:log' }
      }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
];

const router = createRouter({
  history: createWebHistory(),
  routes
});

router.beforeEach(async (to) => {
  const auth = useAuthStore();
  if (to.meta.public) {
    if (auth.isLoggedIn && to.path === '/login') {
      return '/dashboard';
    }
    return true;
  }
  if (!auth.isLoggedIn) {
    return '/login';
  }
  if (!auth.loaded) {
    try {
      await auth.fetchMe();
    } catch {
      auth.logout();
      return '/login';
    }
  }
  if (to.meta.permission && !auth.hasPerm(to.meta.permission)) {
    return '/dashboard';
  }
  return true;
});

export default router;
