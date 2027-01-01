import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { getSession } from '../hooks/useSession'
import apiClient from './apiClient'
import { sessionService } from './sessionService'

vi.mock('../hooks/useSession', () => ({
  getSession: vi.fn(),
}))

vi.mock('./apiClient', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
  },
}))

const mockedGetSession = vi.mocked(getSession)
const mockedApiClient = vi.mocked(apiClient)

describe('sessionService', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mockedGetSession.mockReturnValue({
      token: null,
      username: null,
      roles: [],
      passwordSetupRequired: false,
      isInitialized: true,
      updateToken: vi.fn(),
    })
  })

  afterEach(() => {
    vi.useRealTimers()
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
  })

  it('does not validate or refresh when there is no token', async () => {
    await expect(sessionService.validateSession()).resolves.toBe(false)
    await expect(sessionService.refreshSession()).resolves.toBeNull()
    expect(mockedApiClient.get).not.toHaveBeenCalled()
    expect(mockedApiClient.post).not.toHaveBeenCalled()
  })

  it('returns server validation and refreshed token results', async () => {
    mockedGetSession.mockReturnValue({
      token: 'current-token',
      username: 'alice',
      roles: [],
      passwordSetupRequired: false,
      isInitialized: true,
      updateToken: vi.fn(),
    })
    vi.mocked(mockedApiClient.get).mockResolvedValue({ data: { valid: true } } as never)
    vi.mocked(mockedApiClient.post).mockResolvedValue({ data: { accessToken: 'new-token' } } as never)

    await expect(sessionService.validateSession()).resolves.toBe(true)
    await expect(sessionService.refreshSession()).resolves.toBe('new-token')
    expect(mockedApiClient.get).toHaveBeenCalledWith('/api/v1/auth/validate')
    expect(mockedApiClient.post).toHaveBeenCalledWith('/api/v1/auth/refresh')
  })

  it('returns false and null when the server requests fail', async () => {
    const error = new Error('offline')
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => {})
    mockedGetSession.mockReturnValue({
      token: 'current-token',
      username: 'alice',
      roles: [],
      passwordSetupRequired: false,
      isInitialized: true,
      updateToken: vi.fn(),
    })
    vi.mocked(mockedApiClient.get).mockRejectedValue(error)
    vi.mocked(mockedApiClient.post).mockRejectedValue(error)

    await expect(sessionService.validateSession()).resolves.toBe(false)
    await expect(sessionService.refreshSession()).resolves.toBeNull()
    expect(consoleError).toHaveBeenCalledTimes(2)
  })

  it('refreshes valid sessions on the configured interval', async () => {
    const validateSession = vi.spyOn(sessionService, 'validateSession').mockResolvedValue(true)
    const refreshSession = vi.spyOn(sessionService, 'refreshSession').mockResolvedValue('new-token')
    vi.spyOn(console, 'log').mockImplementation(() => {})
    vi.useFakeTimers()

    const interval = sessionService.startSessionMonitor(1)
    await vi.advanceTimersByTimeAsync(60_000)
    clearInterval(interval)

    expect(validateSession).toHaveBeenCalledOnce()
    expect(refreshSession).toHaveBeenCalledOnce()
  })

  it('logs out when session validation fails', async () => {
    const windowStub = { location: { href: '' } }
    vi.stubGlobal('window', windowStub)
    vi.spyOn(sessionService, 'validateSession').mockResolvedValue(false)
    vi.spyOn(console, 'warn').mockImplementation(() => {})
    vi.useFakeTimers()

    const interval = sessionService.startSessionMonitor(1)
    await vi.advanceTimersByTimeAsync(60_000)
    clearInterval(interval)

    expect(windowStub.location.href).toBe('/login')
  })

  it('returns no remaining time for missing or undecodable session data', () => {
    expect(sessionService.getSessionTimeRemaining()).toBeNull()

    mockedGetSession.mockReturnValue({
      token: 'present',
      username: null,
      roles: [],
      passwordSetupRequired: false,
      isInitialized: true,
      updateToken: vi.fn(),
    })
    expect(sessionService.getSessionTimeRemaining()).toBeNull()

    mockedGetSession.mockImplementation(() => {
      throw new Error('session unavailable')
    })
    expect(sessionService.getSessionTimeRemaining()).toBeNull()
  })
})
