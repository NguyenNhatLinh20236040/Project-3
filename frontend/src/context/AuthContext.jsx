import React, { createContext, useContext, useState, useEffect } from 'react';
import { authApi } from '../api/authApi';

const AuthContext = createContext();

export const AuthProvider = ({ children }) => {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const savedUser = localStorage.getItem('user');
    const token = localStorage.getItem('token');
    if (savedUser && token) {
      try {
        setUser(JSON.parse(savedUser));
      } catch (e) {
        localStorage.removeItem('user');
        localStorage.removeItem('token');
      }
    }
    setLoading(false);

    const handleUnauthorized = () => setUser(null);
    window.addEventListener('auth:unauthorized', handleUnauthorized);
    return () => window.removeEventListener('auth:unauthorized', handleUnauthorized);
  }, []);

  const login = async (username, password) => {
    sessionStorage.removeItem('justLoggedOut');
    const response = await authApi.login({ username, password });
    const userData = {
      id: response.id,
      username: response.username,
      fullName: response.fullName,
      role: response.role,
    };
    localStorage.setItem('token', response.token);
    localStorage.setItem('user', JSON.stringify(userData));
    setUser(userData);
    return userData;
  };

  // The signed-in person changed their own name
  const rename = (fullName) => {
    const renamed = { ...user, fullName };
    localStorage.setItem('user', JSON.stringify(renamed));
    setUser(renamed);
  };

  const logout = () => {
    sessionStorage.setItem('justLoggedOut', '1');
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    setUser(null);
  };

  const isAdmin = user?.role === 'ROLE_ADMIN';
  const isStaff = user?.role === 'ROLE_STAFF' || isAdmin;
  const isCustomer = !user || user?.role === 'ROLE_CUSTOMER';

  return (
    <AuthContext.Provider value={{ user, loading, login, logout, rename, isAdmin, isStaff, isCustomer }}>
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => useContext(AuthContext);
