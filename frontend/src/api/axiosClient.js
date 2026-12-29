import axios from 'axios';

const axiosClient = axios.create({
  baseURL: '/api',
  headers: {
    'Content-Type': 'application/json',
  },
});

axiosClient.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

axiosClient.interceptors.response.use(
  (response) => response.data,
  (error) => {
    const status = error.response?.status;
    const reqUrl = error.config?.url || '';
    if (status === 401 && !reqUrl.includes('/auth/login')) {
      localStorage.removeItem('token');
      localStorage.removeItem('user');
      window.dispatchEvent(new Event('auth:unauthorized'));
    }
    const data = error.response?.data;
    // A rejected form comes back as { field: message }
    const fieldMessage = status === 400 && data && typeof data === 'object' ? Object.values(data)[0] : undefined;
    const message = data?.message || fieldMessage || error.message || 'Đã có lỗi xảy ra';
    return Promise.reject(Object.assign(new Error(message), { status }));
  }
);

export default axiosClient;
