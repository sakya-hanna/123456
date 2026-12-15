import { defineStore } from 'pinia';
import { authApi } from '@/api/auth';

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('bank_crm_token') || '',
    user: null,
    loaded: false
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.token),
    roleCode: (state) => state.user?.roleCode || '',
    isAllScope: (state) =>
      state.user?.dataScope === 'ALL' || state.user?.roleCode === 'ADMIN'
  },
  actions: {
    hasPerm(code) {
      if (!code) return true;
      if (this.user?.roleCode === 'ADMIN') return true;
      return Array.isArray(this.user?.permissions) && this.user.permissions.includes(code);
    },
    async login(payload) {
      const res = await authApi.login(payload);
      this.token = res.token;
      this.user = res.user;
      this.loaded = true;
      localStorage.setItem('bank_crm_token', res.token);
      return res;
    },
    async fetchMe() {
      if (!this.token) {
        this.user = null;
        this.loaded = true;
        return null;
      }
      const user = await authApi.me();
      this.user = user;
      this.loaded = true;
      return user;
    },
    logout() {
      this.token = '';
      this.user = null;
      this.loaded = false;
      localStorage.removeItem('bank_crm_token');
    }
  }
});
