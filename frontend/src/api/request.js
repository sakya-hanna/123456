import axios from 'axios';
import { message } from 'ant-design-vue';

const request = axios.create({
  baseURL: '/api/v1',
  timeout: 15000
});

request.interceptors.request.use((config) => {
  const token = localStorage.getItem('bank_crm_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

request.interceptors.response.use(
  (response) => {
    const res = response.data;
    if (res && typeof res.code === 'number' && res.code !== 200) {
      message.error(res.message || '请求失败');
      return Promise.reject(new Error(res.message || '请求失败'));
    }
    return res?.data !== undefined ? res.data : res;
  },
  (error) => {
    const status = error.response?.status;
    const msg = error.response?.data?.message || error.message || '网络异常';
    if (status === 401) {
      localStorage.removeItem('bank_crm_token');
      if (window.location.pathname !== '/login') {
        window.location.href = '/login';
      }
    }
    message.error(msg);
    return Promise.reject(error);
  }
);

export default request;
