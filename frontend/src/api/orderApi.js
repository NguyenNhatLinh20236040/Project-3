import axiosClient from './axiosClient';

export const orderApi = {
  getOrders: (status) => axiosClient.get('/orders', { params: { status } }),
  getOrderById: (id) => axiosClient.get(`/orders/${id}`),
  getActiveOrderByTable: (tableId, config) => axiosClient.get(`/orders/table/${tableId}/active`, config),
  createOrder: (data) => axiosClient.post('/orders', data),
  createCustomerOrder: (data) => axiosClient.post('/orders/customer', data),
  updateOrderStatus: (orderId, status) => axiosClient.patch(`/orders/${orderId}/status`, null, { params: { status } }),
  updateItemStatus: (itemId, status, from) => axiosClient.patch(`/orders/items/${itemId}/status`, null, { params: { status, from } }),
  cancelItem: (itemId, data) => axiosClient.post(`/orders/items/${itemId}/cancel`, data),
  moveOrder: (orderId, fromTableId, tableId) =>
    axiosClient.post(`/orders/${orderId}/move`, null, { params: { fromTableId, tableId } }),
  checkout: (orderId, checkoutData) => axiosClient.post(`/orders/${orderId}/checkout`, checkoutData),
};
