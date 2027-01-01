import { render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useSession } from '../hooks/useSession'
import { ProtectedRoute } from './ProtectedRoute'

vi.mock('../hooks/useSession', () => ({
  useSession: vi.fn(),
}))

const mockUseSession = vi.mocked(useSession)

describe('ProtectedRoute', () => {
  beforeEach(() => {
    mockUseSession.mockReset()
  })

  const renderRoute = () => render(
    <MemoryRouter initialEntries={['/private']}>
      <Routes>
        <Route path="/private" element={<ProtectedRoute><p>Private content</p></ProtectedRoute>} />
        <Route path="/login" element={<p>Login page</p>} />
        <Route path="/first-login-password" element={<p>Password setup page</p>} />
      </Routes>
    </MemoryRouter>,
  )

  it('shows a loading indicator before session initialization', () => {
    mockUseSession.mockReturnValue({
      token: null,
      username: null,
      roles: [],
      passwordSetupRequired: false,
      isInitialized: false,
      isAuthenticated: false,
      login: vi.fn(),
      logout: vi.fn(),
    })

    const { container } = renderRoute()

    expect(container.querySelector('.ant-spin')).toBeInTheDocument()
    expect(screen.queryByText('Private content')).not.toBeInTheDocument()
  })

  it('redirects unauthenticated users to login', () => {
    mockUseSession.mockReturnValue({
      token: null,
      username: null,
      roles: [],
      passwordSetupRequired: false,
      isInitialized: true,
      isAuthenticated: false,
      login: vi.fn(),
      logout: vi.fn(),
    })

    renderRoute()

    expect(screen.getByText('Login page')).toBeInTheDocument()
  })

  it('redirects users who must set a password', () => {
    mockUseSession.mockReturnValue({
      token: 'token',
      username: 'admin',
      roles: ['ADMIN'],
      passwordSetupRequired: true,
      isInitialized: true,
      isAuthenticated: true,
      login: vi.fn(),
      logout: vi.fn(),
    })

    renderRoute()

    expect(screen.getByText('Password setup page')).toBeInTheDocument()
  })

  it('renders protected content for an initialized authenticated user', () => {
    mockUseSession.mockReturnValue({
      token: 'token',
      username: 'alice',
      roles: ['VIEWER'],
      passwordSetupRequired: false,
      isInitialized: true,
      isAuthenticated: true,
      login: vi.fn(),
      logout: vi.fn(),
    })

    renderRoute()

    expect(screen.getByText('Private content')).toBeInTheDocument()
  })
})
