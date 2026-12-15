import request from './request';

export const authApi = {
  login(data) {
    return request.post('/auth/login', data);
  },
  me() {
    return request.get('/auth/me');
  },
  changePassword(data) {
    return request.put('/auth/password', data);
  }
};
