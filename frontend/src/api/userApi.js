import axiosClient from './axiosClient';

export const userApi = {
  getUsers: () => axiosClient.get('/users'),
  createUser: (data) => axiosClient.post('/users', data),
  updateUser: (id, data) => axiosClient.put(`/users/${id}`, data),
  setActive: (id, active) => axiosClient.patch(`/users/${id}/active`, null, { params: { active } }),
  resetPassword: (id, password) => axiosClient.put(`/users/${id}/password`, { password }),
};
