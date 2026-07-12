import axios from 'axios';
import { clearSession, getSession } from '../hooks/useSession';

const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_URL ?? 'http://localhost:8080',
  withCredentials: true,
});

apiClient.interceptors.request.use(
  (config) => {
    const { token } = getSession();
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;
    const requestUrl = String(originalRequest?.url ?? '');
    const isAuthEndpoint =
      requestUrl.includes('/auth/login') ||
      requestUrl.includes('/auth/refresh') ||
      requestUrl.includes('/auth/first-login-password') ||
      requestUrl.includes('/auth/set-password');

    const errorCode = error.response?.data?.errorCode;
    const errorMessage = error.response?.data?.message;

    if (
      error.response?.status === 403 &&
      (errorCode === 'PASSWORD_SETUP_REQUIRED' || errorMessage === 'PASSWORD_SETUP_REQUIRED')
    ) {
      window.location.href = '/first-login-password';
      return Promise.reject(error);
    }

    if (error.response?.status === 401 && !originalRequest._retry && !isAuthEndpoint) {
      originalRequest._retry = true;
      try {
        const refreshResponse = await apiClient.post('/api/v1/auth/refresh');
        const newToken = refreshResponse.data?.accessToken;
        if (!newToken) {
          clearSession();
          window.location.href = '/login';
          return Promise.reject(new Error('No access token in refresh response'));
        }
        const { updateToken } = getSession();
        updateToken(newToken);
        originalRequest.headers.Authorization = `Bearer ${newToken}`;
        return apiClient(originalRequest);
      } catch (refreshError) {
        clearSession();
        window.location.href = '/login';
        return Promise.reject(refreshError);
      }
    }
    return Promise.reject(error);
  }
);

export { apiClient };
export default apiClient;
