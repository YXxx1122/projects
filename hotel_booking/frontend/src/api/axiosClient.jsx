import axios from 'axios';

// 创建一个自定义的 axios 实例
const axiosClient = axios.create({
  headers: {
    // 'Content-Type': 'application/json',
  },
});

// 1. 请求拦截器：自动带上 Token
axiosClient.interceptors.request.use(
  (config) => {
    // 👇 核心逻辑：判断当前是不是在管理端页面
    const isAdminPath = window.location.pathname.startsWith('/admin');
    
    // 如果是管理端，拿 adminToken；否则拿普通用户的 token
    const token = isAdminPath 
      ? localStorage.getItem('adminToken') 
      : localStorage.getItem('token');

    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => {
    return Promise.reject(error);
  }
);

// 2. 响应拦截器：统一处理数据格式和错误
// axiosClient.interceptors.response.use(
//   (response) => {
//     // 直接返回数据部分，不用每次 response.data
//     return response.data;
//   },
//   (error) => {
//     // 统一处理 Token 过期的逻辑
//     if (error.response && error.response.status === 401) {
//       alert('登录已过期，请重新登录');
//       localStorage.removeItem('token');
//       window.location.href = '/login'; // 强制跳回登录页
//     }
//     return Promise.reject(error);
//   }
// );

export default axiosClient;