import api from './apiClient';

export interface User {
  id: number;
  username: string;
  role: string;
}

export interface LoginRequest {
  username: string;
  password: string;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  username: string;
}

export interface Vulnerability {
  id: number;
  title: string;
  severity: string;
  description: string;
  status: string;
  cveId: string;
  source: string;
  createdAt: string;
  updatedAt: string;
  publishedDate?: string;
  affectedVersions?: string[];
  safeVersions?: string[];
}

export interface PaginatedResponse<T> {
  content: T[];
  pageable: {
    pageNumber: number;
    pageSize: number;
    sort: any;
  };
  totalElements: number;
  totalPages: number;
  last: boolean;
  size: number;
  number: number;
  first: boolean;
  numberOfElements: number;
  empty: boolean;
}

// Auth API
export const authAPI = {
  login: (data: LoginRequest) => api.post<LoginResponse>('/auth/login', data),
  register: (data: LoginRequest & { role?: string }) =>
    api.post<User>('/auth/register', data),
  validateToken: (token: string) =>
    api.get('/auth/validate', {
      headers: { Authorization: `Bearer ${token}` },
    }),
};

// Vulnerability API
export const vulnerabilityAPI = {
  getAll: (page = 0, size = 10) =>
    api.get<PaginatedResponse<Vulnerability>>('/vulnerabilities', {
      params: { page, size },
    }),
  getById: (id: number) =>
    api.get<Vulnerability>(`/vulnerabilities/${id}`),
  create: (data: Partial<Vulnerability>) =>
    api.post<Vulnerability>('/vulnerabilities', data),
  update: (id: number, data: Partial<Vulnerability>) =>
    api.put<Vulnerability>(`/vulnerabilities/${id}`, data),
  delete: (id: number) => api.delete(`/vulnerabilities/${id}`),
  search: (keyword: string, page = 0, size = 10) =>
    api.get<PaginatedResponse<Vulnerability>>('/vulnerabilities/search', {
      params: { keyword, page, size },
    }),
  filterBySeverity: (severity: string, page = 0, size = 10) =>
    api.get<PaginatedResponse<Vulnerability>>(
      '/vulnerabilities/filter/severity',
      { params: { severity, page, size } }
    ),
  filterByStatus: (status: string, page = 0, size = 10) =>
    api.get<PaginatedResponse<Vulnerability>>(
      '/vulnerabilities/filter/status',
      { params: { status, page, size } }
    ),
  filterByCombined: (
    severity: string,
    status: string,
    page = 0,
    size = 10
  ) =>
    api.get<PaginatedResponse<Vulnerability>>(
      '/vulnerabilities/filter/combined',
      { params: { severity, status, page, size } }
    ),
  scanPom: (file: File) => {
    const formData = new FormData();
    formData.append('file', file);
    return api.post('/vulnerabilities/scan', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },
  checkVulnerabilities: (file: File) => {
    const formData = new FormData();
    formData.append('file', file);
    return api.post('/vulnerabilities/scan/check-vulnerabilities', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },
};

// CVE API
export const cveAPI = {
  search: (keyword: string) =>
    api.get<Vulnerability[]>('/cves/search', {
      params: { keyword },
    }),
};

// User API
export const userAPI = {
  getAll: () => api.get<User[]>('/users'),
  getById: (id: number) => api.get<User>(`/users/${id}`),
  create: (data: Partial<User>) => api.post<User>('/users', data),
  update: (id: number, data: Partial<User>) =>
    api.put<User>(`/users/${id}`, data),
  delete: (id: number) => api.delete(`/users/${id}`),
};
