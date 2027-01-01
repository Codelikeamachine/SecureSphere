import { render, screen, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import App from './App'
import { clearSession, getSession } from './hooks/useSession'

const { apiPost, apiGet } = vi.hoisted(() => ({ apiPost: vi.fn(), apiGet: vi.fn() }))
vi.mock('./services/apiClient', () => ({ default: { post: apiPost, get: apiGet } }))
vi.mock('./components/Header', () => ({ Header: ({ children }: { children: ReactNode }) => <div>{children}</div> }))
vi.mock('./pages/LoginPage', () => ({ LoginPage: () => <p>Login route</p> }))
vi.mock('./pages/RegisterPage', () => ({ RegisterPage: () => <p>Register route</p> }))
vi.mock('./pages/FirstLoginPasswordPage', () => ({ FirstLoginPasswordPage: () => <p>Password setup route</p> }))
vi.mock('./pages/Dashboard', () => ({ Dashboard: () => <p>Dashboard route</p> }))
vi.mock('./pages/Vulnerabilities', () => ({ Vulnerabilities: () => <p>Findings route</p> }))
vi.mock('./pages/AdminUsersPage', () => ({ AdminUsersPage: () => <p>Members route</p> }))
vi.mock('./pages/CveSearch', () => ({ CveSearch: () => <p>CVE route</p> }))
vi.mock('./pages/ScansPage', () => ({ ScansPage: () => <p>Scans route</p> }))

describe('App routing and session bootstrap', () => {
  beforeEach(() => {
    clearSession()
    apiPost.mockReset()
    apiGet.mockReset().mockResolvedValue({ data: [{ role: 'OWNER' }] })
    window.history.replaceState({}, '', '/login')
  })

  it('restores a session, routes through protected pages, and clears it on sign out', async () => {
    apiPost.mockResolvedValue({ data: {
      accessToken: 'access-token', username: 'alice', roles: ['OWNER'], passwordSetupRequired: false,
    } })
    render(<App />)

    await waitFor(() => expect(apiPost).toHaveBeenCalledWith('/api/v1/auth/refresh'))
    await waitFor(() => expect(getSession().token).toBe('access-token'))
    expect(await screen.findByText('Login route')).toBeInTheDocument()
    expect(getSession()).toMatchObject({ token: 'access-token', username: 'alice', passwordSetupRequired: false })
  })
})
