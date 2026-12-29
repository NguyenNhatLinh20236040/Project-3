const HOME_BY_ROLE = {
  ROLE_ADMIN: '/admin/dashboard',
  ROLE_STAFF: '/pos/tables',
  ROLE_KITCHEN: '/kitchen',
};

export const workspaceHome = (role) => HOME_BY_ROLE[role] || '/';
