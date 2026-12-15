import request from './request';

export const churnApi = {
  /**
   * 分页多条件查询客户流失预警与已流失记录
   */
  pageChurns(params) {
    return request.get('/churns', { params });
  },

  /**
   * 获取当前数据范围下的流失状态汇总与风险敞口 AUM
   */
  getStats() {
    return request.get('/churns/stats');
  },

  /**
   * 手动触发全行客户流失预警检测（仅管理员/销售经理）
   */
  scanWarnings() {
    return request.post('/churns/scan');
  },

  /**
   * 查询某条流失记录下的全部暂缓挽留措施时间轴
   */
  listReprieves(churnId) {
    return request.get(`/churns/${churnId}/reprieves`);
  },

  /**
   * 执行暂缓流失：新增挽留措施（预警中自动流转为暂缓流失）
   */
  addReprieve(churnId, data) {
    return request.post(`/churns/${churnId}/reprieves`, data);
  },

  /**
   * 挽留成功：解除预警并恢复正式客户为正常状态
   */
  recoverChurn(churnId, data = {}) {
    return request.post(`/churns/${churnId}/recover`, data);
  },

  /**
   * 确认流失：填写流失原因并同步置客户为已流失
   */
  confirmLoss(churnId, data) {
    return request.post(`/churns/${churnId}/confirm-loss`, data);
  }
};
