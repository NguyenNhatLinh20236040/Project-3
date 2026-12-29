import axiosClient from './axiosClient';

export const kitchenApi = {
  getItems: () => axiosClient.get('/kitchen/items'),
  setAvailability: (menuItemId, available) =>
    axiosClient.patch(`/kitchen/menu-items/${menuItemId}/availability`, null, { params: { available } }),
};
