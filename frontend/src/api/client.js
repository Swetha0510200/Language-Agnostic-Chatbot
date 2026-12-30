import axios from 'axios';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api';

const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 185000,
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('lac_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.code === 'ECONNABORTED') {
      error.friendlyMessage =
        'The response took longer than expected. If Ollama is warming up a local model for the first time, please wait a few seconds and try again.';
    } else if (!error.response) {
      error.friendlyMessage = navigator.onLine
        ? 'Cannot reach the backend server. Please verify the Spring Boot server is running on port 8080.'
        : 'You appear to be offline. Please check your internet or local network connection.';
    } else if (error.response.status === 401) {
      localStorage.removeItem('lac_token');
      localStorage.removeItem('lac_user');
      if (!window.location.pathname.startsWith('/login') && !window.location.pathname.startsWith('/register')) {
        window.location.href = '/login';
      }
      error.friendlyMessage = error.response.data?.message || 'Your session has expired. Please sign in again.';
    } else {
      error.friendlyMessage =
        error.response.data?.message ||
        `Request failed with status ${error.response.status}`;
    }
    return Promise.reject(error);
  }
);

export default api;
