import apiClient from './apiClient';

export interface LoginRequest {
  username: string;
  password: string;
}

export interface RegisterRequest extends LoginRequest {
  email: string;
  organizationName: string;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  username: string;
  role: string;
  passwordSetupRequired: boolean;
}

export const authApi = {
  login: (payload: LoginRequest) => apiClient.post<LoginResponse>('/api/v1/auth/login', payload),
  register: (payload: RegisterRequest) => apiClient.post('/api/v1/auth/register', payload),
  logout: () => apiClient.post('/api/v1/auth/signout'),
  refresh: () => apiClient.post<LoginResponse>('/api/v1/auth/refresh'),
  validate: () => apiClient.get<{ valid: boolean; username: string; role: string }>('/api/v1/auth/validate'),
};
