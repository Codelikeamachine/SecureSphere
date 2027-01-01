import { fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { clearSession, getSession, setSession } from '../hooks/useSession'
import apiClient from '../services/apiClient'
import { Header as SimpleHeader } from './SimpleHeader'

vi.mock('../services/apiClient', () => ({ default: { post: vi.fn() } }))
const mockedPost = vi.mocked(apiClient.post)

function renderHeader() {
  return render(
    <MemoryRouter initialEntries={['/login']}>
      <Routes>
        <Route path="*" element={<><SimpleHeader /><p>Route: {window.location.pathname}</p></>} />
        <Route path="/login" element={<><SimpleHeader /><p>Login destination</p></>} />
        <Route path="/register" element={<><SimpleHeader /><p>Register destination</p></>} />
        <Route path="/dashboard" element={<><SimpleHeader /><p>Dashboard destination</p></>} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('SimpleHeader', () => {
  afterEach(() => vi.restoreAllMocks())

  beforeEach(() => {
    vi.clearAllMocks()
    clearSession()
  })

  it('navigates to login and registration while signed out', async () => {
    const view = renderHeader()
    fireEvent.click(screen.getByRole('button', { name: 'Login' }))
    expect(await screen.findByText('Login destination')).toBeInTheDocument()
    view.unmount()

    renderHeader()
    fireEvent.click(screen.getByRole('button', { name: 'Register' }))
    expect(await screen.findByText('Register destination')).toBeInTheDocument()
  })

  it('clears local session and navigates to login after logout failure', async () => {
    setSession({ token: 'token', username: 'alice', roles: ['USER'], passwordSetupRequired: false })
    mockedPost.mockRejectedValue(new Error('offline'))
    vi.spyOn(console, 'error').mockImplementation(() => undefined)
    renderHeader()

    fireEvent.click(screen.getByRole('button', { name: /alice/ }))
    fireEvent.click(await screen.findByText('Logout'))

    expect(await screen.findByText('Login destination')).toBeInTheDocument()
    expect(mockedPost).toHaveBeenCalledWith('/api/auth/logout')
    expect(getSession().token).toBeNull()
  })
})
