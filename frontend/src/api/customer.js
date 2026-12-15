import request from './request';

export const customerApi = {
  /**
   * 多条件分页查询正式客户档案
   */
  pageCustomers(params) {
    return request.get('/customers', { params });
  },

  /**
   * 查询单个客户详情（含授权明文手机号、未活跃天数、订单数）
   */
  getCustomerDetail(id) {
    return request.get(`/customers/${id}`);
  },

  /**
   * 新增正式客户档案
   */
  createCustomer(data) {
    return request.post('/customers', data);
  },

  /**
   * 编辑正式客户档案
   */
  updateCustomer(id, data) {
    return request.put(`/customers/${id}`, data);
  },

  /**
   * 逻辑删除正式客户
   */
  deleteCustomer(id) {
    return request.delete(`/customers/${id}`);
  },

  /**
   * 客户管户移交（同步更新未闭环流失记录负责人）
   */
  transferCustomer(id, data) {
    return request.post(`/customers/${id}/transfer`, data);
  },

  /**
   * 查询客户历史金融业务订单列表
   */
  listOrders(id) {
    return request.get(`/customers/${id}/orders`);
  },

  /**
   * 录入客户新金融业务单（自动维护上次下单时间、AUM 及流失预警自动挽回）
   */
  createOrder(id, data) {
    return request.post(`/customers/${id}/orders`, data);
  },

  /**
   * 拉取可指派/移交的启用员工下拉列表（共享接口契约）
   */
  listManagers() {
    return request.get('/system/users/managers');
  }
};
