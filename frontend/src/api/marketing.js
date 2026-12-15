import request from '@/api/request';

export const BANK_CUSTOMER_LEVELS = [
  '普通客户',
  '重点开发客户',
  '大客户',
  '合作伙伴',
  '战略合作伙伴'
];

export const BANK_CHANCE_SOURCES = [
  '网点到访',
  '存量转介',
  '线上申请',
  '企业宣讲',
  '外呼线索'
];

export const BANK_REGION_OPTIONS = [
  '华东-上海',
  '华东-杭州',
  '华东-南京',
  '华北-北京',
  '华南-深圳',
  '华南-广州',
  '华中-武汉',
  '西南-成都'
];

export const LEVEL_TAG_META = {
  普通客户: { color: 'default', badge: '#64748b' },
  重点开发客户: { color: 'processing', badge: '#1d5fd1' },
  大客户: { color: 'gold', badge: '#b8860b' },
  合作伙伴: { color: 'cyan', badge: '#0f766e' },
  战略合作伙伴: { color: 'purple', badge: '#6d28d9' }
};

export const DEV_STATUS_META = {
  0: { label: '待启动', color: 'default', dot: '#94a3b8' },
  1: { label: '跟进开发中', color: 'processing', dot: '#1d5fd1' },
  2: { label: '开发成功（已转正）', color: 'success', dot: '#10b981' },
  3: { label: '开发失败（已归档）', color: 'error', dot: '#ef4444' }
};

export const marketingApi = {
  pageChances(params) {
    return request.get('/sale-chances', { params });
  },
  fetchChanceStats() {
    return request.get('/sale-chances/stats');
  },
  detectCollision(params) {
    return request.get('/sale-chances/check-collision', { params });
  },
  getChanceDetail(id) {
    return request.get(`/sale-chances/${id}`);
  },
  createChance(payload) {
    return request.post('/sale-chances', payload);
  },
  updateChance(id, payload) {
    return request.put(`/sale-chances/${id}`, payload);
  },
  deleteChance(id) {
    return request.delete(`/sale-chances/${id}`);
  },
  assignChance(id, payload) {
    return request.post(`/sale-chances/${id}/assign`, payload);
  },
  archiveChance(id, payload) {
    return request.post(`/sale-chances/${id}/archive`, payload);
  },
  pageAssignedChances(params) {
    return request.get('/dev-plans/chances', { params });
  },
  listPlans(chanceId) {
    return request.get('/dev-plans', { params: { chanceId } });
  },
  createPlan(payload) {
    return request.post('/dev-plans', payload);
  },
  updatePlan(id, payload) {
    return request.put(`/dev-plans/${id}`, payload);
  },
  deletePlan(id) {
    return request.delete(`/dev-plans/${id}`);
  },
  listAssignableManagers() {
    return request.get('/system/users/managers');
  }
};
