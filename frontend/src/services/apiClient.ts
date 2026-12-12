import axios from 'axios';
import { clearSession, getSession } from '../hooks/useSession';

const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_URL ?? 'http://localhost:8080',
  withCredentials: true,
});

let refreshPromise: Promise<string> | null = null;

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
        if (!refreshPromise) {
          refreshPromise = apiClient.post('/api/v1/auth/refresh')
            .then((refreshResponse) => {
              const token = refreshResponse.data?.accessToken;
              if (!token) throw new Error('No access token in refresh response');
              return token as string;
            })
            .finally(() => { refreshPromise = null; });
        }
        const newToken = await refreshPromise;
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
