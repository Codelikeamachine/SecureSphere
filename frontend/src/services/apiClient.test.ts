import { AxiosError, type AxiosAdapter, type AxiosResponse } from 'axios'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { clearSession, getSession } from '../hooks/useSession'
import apiClient from './apiClient'

vi.mock('../hooks/useSession', () => ({
  clearSession: vi.fn(),
  getSession: vi.fn(),
}))

const mockedGetSession = vi.mocked(getSession)
const mockedClearSession = vi.mocked(clearSession)
const originalAdapter = apiClient.defaults.adapter
let currentToken = 'current-token'

function response(config: Parameters<AxiosAdapter>[0], status: number, data: unknown): AxiosResponse {
  return {
    config,
    data,
    headers: {},
    status,
    statusText: status === 200 ? 'OK' : 'Unauthorized',
  }
}

function unauthorized(config: Parameters<AxiosAdapter>[0]) {
  return new AxiosError(
    'Unauthorized',
    'ERR_BAD_REQUEST',
    config,
    undefined,
    response(config, 401, { message: 'Unauthorized' }),
  )
}

describe('apiClient interceptors', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    currentToken = 'current-token'
    mockedGetSession.mockReturnValue({
      token: 'current-token',
      username: 'alice',
      roles: [],
      passwordSetupRequired: false,
      isInitialized: true,
      updateToken: vi.fn(),
    })
  })

  afterEach(() => {
    apiClient.defaults.adapter = originalAdapter
    vi.unstubAllGlobals()
  })

  it('adds the current bearer token to requests', async () => {
    const adapter = vi.fn<AxiosAdapter>(async (config) =>
      response(config, 200, { authenticated: true }))
    apiClient.defaults.adapter = adapter

    await expect(apiClient.get('/private')).resolves.toMatchObject({
      data: { authenticated: true },
    })

    expect(adapter.mock.calls[0][0].headers.get('Authorization')).toBe('Bearer current-token')
  })

  it('preserves rejections from earlier request interceptors', async () => {
    const error = new Error('request rejected')
    const interceptorId = apiClient.interceptors.request.use(() => Promise.reject(error))

    try {
      await expect(apiClient.get('/private')).rejects.toBe(error)
    } finally {
      apiClient.interceptors.request.eject(interceptorId)
    }
  })

  it('leaves the authorization header absent when there is no token', async () => {
    mockedGetSession.mockReturnValue({
      token: null,
      username: null,
      roles: [],
      passwordSetupRequired: false,
      isInitialized: true,
      updateToken: vi.fn(),
    })
    const adapter = vi.fn<AxiosAdapter>(async (config) => response(config, 200, {}))
    apiClient.defaults.adapter = adapter

    await apiClient.get('/public')

    expect(adapter.mock.calls[0][0].headers.get('Authorization')).toBeUndefined()
  })

  it('refreshes once after a protected request returns 401', async () => {
    const updateToken = vi.fn((token: string) => {
      currentToken = token
    })
    mockedGetSession.mockImplementation(() => ({
      token: currentToken,
      username: 'alice',
      roles: [],
      passwordSetupRequired: false,
      isInitialized: true,
      updateToken,
    }))
    const adapter = vi.fn<AxiosAdapter>(async (config) => {
      if (config.url === '/api/v1/auth/refresh') {
        return response(config, 200, { accessToken: 'refreshed-token' })
      }
      if (config.headers.get('Authorization') === 'Bearer refreshed-token') {
        return response(config, 200, { data: 'protected' })
      }
      throw unauthorized(config)
    })
    apiClient.defaults.adapter = adapter

    await expect(apiClient.get('/private')).resolves.toMatchObject({
      data: { data: 'protected' },
    })

    expect(updateToken).toHaveBeenCalledWith('refreshed-token')
    expect(adapter).toHaveBeenCalledTimes(3)
  })

  it('redirects when password setup is required', async () => {
    const windowStub = { location: { href: '' } }
    vi.stubGlobal('window', windowStub)
    const adapter = vi.fn<AxiosAdapter>(async (config) => {
      throw new AxiosError(
        'Forbidden',
        'ERR_BAD_REQUEST',
        config,
        undefined,
        response(config, 403, { errorCode: 'PASSWORD_SETUP_REQUIRED' }),
      )
    })
    apiClient.defaults.adapter = adapter

    await expect(apiClient.get('/private')).rejects.toMatchObject({
      response: { status: 403 },
    })

    expect(windowStub.location.href).toBe('/first-login-password')
    expect(mockedClearSession).not.toHaveBeenCalled()
  })

  it('clears the session and redirects to login when token refresh fails', async () => {
    const windowStub = { location: { href: '' } }
    vi.stubGlobal('window', windowStub)
    const adapter = vi.fn<AxiosAdapter>(async (config) => {
      throw unauthorized(config)
    })
    apiClient.defaults.adapter = adapter

    await expect(apiClient.get('/private')).rejects.toMatchObject({
      response: { status: 401 },
    })

    expect(mockedClearSession).toHaveBeenCalledOnce()
    expect(windowStub.location.href).toBe('/login')
  })

  it('does not try to refresh an unauthorized login request', async () => {
    const windowStub = { location: { href: '' } }
    vi.stubGlobal('window', windowStub)
    apiClient.defaults.adapter = vi.fn<AxiosAdapter>(async (config) => {
      throw unauthorized(config)
    })

    await expect(apiClient.post('/api/v1/auth/login', {})).rejects.toMatchObject({
      response: { status: 401 },
    })

    expect(mockedClearSession).not.toHaveBeenCalled()
    expect(windowStub.location.href).toBe('')
  })

  it('rejects an empty refresh token and logs the user out', async () => {
    const windowStub = { location: { href: '' } }
    vi.stubGlobal('window', windowStub)
    const adapter = vi.fn<AxiosAdapter>(async (config) => {
      if (config.url === '/api/v1/auth/refresh') {
        return response(config, 200, {})
      }
      throw unauthorized(config)
    })
    apiClient.defaults.adapter = adapter

    await expect(apiClient.get('/private')).rejects.toThrow('No access token in refresh response')

    expect(mockedClearSession).toHaveBeenCalledOnce()
    expect(windowStub.location.href).toBe('/login')
  })
})
