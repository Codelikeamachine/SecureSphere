import { beforeEach, describe, expect, it, vi } from 'vitest'
import apiClient from './apiClient'
import { authApi } from './platformApi'

vi.mock('./apiClient', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
  },
}))

const mockedApiClient = vi.mocked(apiClient)

describe('authApi', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it.each([
    ['login', () => authApi.login({ username: 'alice', password: 'secret' }), 'post', '/api/v1/auth/login'],
    ['register', () => authApi.register({
      username: 'alice',
      password: 'secret',
      email: 'alice@example.test',
      organizationName: 'Northstar',
    }), 'post', '/api/v1/auth/register'],
    ['logout', () => authApi.logout(), 'post', '/api/v1/auth/signout'],
    ['refresh', () => authApi.refresh(), 'post', '/api/v1/auth/refresh'],
    ['validate', () => authApi.validate(), 'get', '/api/v1/auth/validate'],
  ] as const)('sends the %s request to its endpoint', (_name, invoke, method, endpoint) => {
    invoke()
    expect(mockedApiClient[method]).toHaveBeenCalledWith(endpoint, ...(method === 'post' && endpoint.endsWith('/login')
      ? [{ username: 'alice', password: 'secret' }]
      : method === 'post' && endpoint.endsWith('/register')
        ? [{
          username: 'alice',
          password: 'secret',
          email: 'alice@example.test',
          organizationName: 'Northstar',
        }]
        : []))
  })
})
