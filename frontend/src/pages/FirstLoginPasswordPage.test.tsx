import { render, screen } from '@testing-library/react'
import { fireEvent } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { clearSession, getSession, setSession } from '../hooks/useSession'
import apiClient from '../services/apiClient'
import { FirstLoginPasswordPage } from './FirstLoginPasswordPage'

vi.mock('../services/apiClient', () => ({ default: { post: vi.fn() } }))
vi.mock('antd', async () => {
  const actual = await vi.importActual<typeof import('antd')>('antd')
  return {
    ...actual,
    message: { success: vi.fn(), error: vi.fn() },
  }
})

const mockedPost = vi.mocked(apiClient.post)

function renderPasswordPage() {
  return render(
    <MemoryRouter initialEntries={['/first-login-password']}>
      <Routes>
        <Route path="/first-login-password" element={<FirstLoginPasswordPage />} />
        <Route path="/login" element={<p>Login route</p>} />
        <Route path="/dashboard" element={<p>Dashboard route</p>} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('FirstLoginPasswordPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    clearSession()
  })

  it('redirects users without a token to login', async () => {
    renderPasswordPage()

    expect(await screen.findByText('Login route')).toBeInTheDocument()
    expect(mockedPost).not.toHaveBeenCalled()
  })

  it('redirects users who no longer need password setup to the dashboard', async () => {
    setSession({ token: 'token', username: 'alice', roles: [], passwordSetupRequired: false })

    renderPasswordPage()

    expect(await screen.findByText('Dashboard route')).toBeInTheDocument()
  })

  it('rejects mismatched passwords before sending a request', async () => {
    setSession({ token: 'token', username: 'alice', roles: ['ADMIN'], passwordSetupRequired: true })
    renderPasswordPage()

    fireEvent.change(screen.getByLabelText('New Password'), { target: { value: 'new-password' } })
    fireEvent.change(screen.getByLabelText('Confirm Password'), { target: { value: 'different-password' } })
    fireEvent.click(screen.getByRole('button', { name: 'Save Password' }))

    expect(await screen.findByText('Passwords do not match')).toBeInTheDocument()
    expect(mockedPost).not.toHaveBeenCalled()
  })

  it('sets the password, updates session state, and navigates to dashboard', async () => {
    setSession({ token: 'token', username: 'alice', roles: ['ADMIN'], passwordSetupRequired: true })
    mockedPost.mockResolvedValue({ data: {} } as never)
    renderPasswordPage()

    fireEvent.change(screen.getByLabelText('New Password'), { target: { value: 'new-password' } })
    fireEvent.change(screen.getByLabelText('Confirm Password'), { target: { value: 'new-password' } })
    fireEvent.click(screen.getByRole('button', { name: 'Save Password' }))

    expect(await screen.findByText('Dashboard route')).toBeInTheDocument()
    expect(mockedPost).toHaveBeenCalledWith('/api/v1/auth/set-password', { password: 'new-password' })
    expect(getSession()).toMatchObject({ token: 'token', username: 'alice', roles: ['ADMIN'], passwordSetupRequired: false })
  })

  it('shows the server message when password update fails', async () => {
    setSession({ token: 'token', username: 'alice', roles: [], passwordSetupRequired: true })
    mockedPost.mockRejectedValue({ response: { data: { message: 'Password is too weak' } } })
    renderPasswordPage()

    fireEvent.change(screen.getByLabelText('New Password'), { target: { value: 'new-password' } })
    fireEvent.change(screen.getByLabelText('Confirm Password'), { target: { value: 'new-password' } })
    fireEvent.click(screen.getByRole('button', { name: 'Save Password' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Password is too weak')
  })
})
