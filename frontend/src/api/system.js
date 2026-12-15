import request from './request';

export const systemApi = {
  getManagerOptions() {
    return request.get('/system/users/managers');
  },
  getUsers(params) {
    return request.get('/system/users', { params });
  },
  createUser(data) {
    return request.post('/system/users', data);
  },
  updateUser(id, data) {
    return request.put(`/system/users/${id}`, data);
  },
  updateUserStatus(id, status) {
    return request.put(`/system/users/${id}/status`, { status });
  },
  resetUserPassword(id, newPassword) {
    return request.put(`/system/users/${id}/reset-password`, { newPassword });
  },
  deleteUser(id) {
    return request.delete(`/system/users/${id}`);
  },
  getRoles() {
    return request.get('/system/roles');
  },
  getPermissionDict() {
    return request.get('/system/roles/permission-dict');
  },
  createRole(data) {
    return request.post('/system/roles', data);
  },
  updateRole(id, data) {
    return request.put(`/system/roles/${id}`, data);
  },
  deleteRole(id) {
    return request.delete(`/system/roles/${id}`);
  },
  getLogs(params) {
    return request.get('/system/logs', { params });
  }
};
