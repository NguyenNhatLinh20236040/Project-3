import axiosClient from './axiosClient';

export const kitchenApi = {
  // Gives up before the next refresh, so a hanging network shows as a lost connection
  getItems: () => axiosClient.get('/kitchen/items', { timeout: 4000 }),
  setAvailability: (menuItemId, available) =>
    axiosClient.patch(`/kitchen/menu-items/${menuItemId}/availability`, null, { params: { available } }),
};
