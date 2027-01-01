import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import apiClient from '../services/apiClient'
import { setSession } from '../hooks/useSession'
import { LoginPage } from './LoginPage'

vi.mock('../services/apiClient', () => ({ default: { post: vi.fn() } }))
vi.mock('../hooks/useSession', () => ({ setSession: vi.fn() }))
vi.mock('antd', async () => {
  const actual = await vi.importActual<typeof import('antd')>('antd')
  return {
    ...actual,
    message: { info: vi.fn(), success: vi.fn(), error: vi.fn() },
  }
})

const mockedPost = vi.mocked(apiClient.post)
const mockedSetSession = vi.mocked(setSession)

function renderLogin() {
  return render(
    <MemoryRouter initialEntries={['/login']}>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/dashboard" element={<p>Dashboard route</p>} />
        <Route path="/first-login-password" element={<p>Password setup route</p>} />
        <Route path="/register" element={<p>Registration route</p>} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('LoginPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('renders the login form and registration link', () => {
    renderLogin()

    expect(screen.getByRole('heading', { name: 'Welcome back' })).toBeInTheDocument()
    expect(screen.getByPlaceholderText('Your username')).toBeInTheDocument()
    expect(screen.getByPlaceholderText('Your password')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Create an organization' })).toHaveAttribute('href', '/register')
  })

  it('validates required credentials without calling the API', async () => {
    const user = userEvent.setup()
    renderLogin()

    await user.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(await screen.findByText('Enter your username')).toBeInTheDocument()
    expect(screen.getByText('Enter your password')).toBeInTheDocument()
    expect(mockedPost).not.toHaveBeenCalled()
  })

  it('stores a successful session and navigates to the dashboard', async () => {
    const user = userEvent.setup()
    mockedPost.mockResolvedValue({
      data: { accessToken: 'access-token', username: 'alice', roles: ['VIEWER'], passwordSetupRequired: false },
    } as never)
    renderLogin()

    await user.type(screen.getByPlaceholderText('Your username'), 'alice')
    await user.type(screen.getByPlaceholderText('Your password'), 'correct-password')
    await user.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(await screen.findByText('Dashboard route')).toBeInTheDocument()
    expect(mockedSetSession).toHaveBeenCalledWith({
      token: 'access-token',
      username: 'alice',
      roles: ['VIEWER'],
      passwordSetupRequired: false,
    })
  })

  it('routes first-login accounts to password setup and handles missing roles', async () => {
    const user = userEvent.setup()
    mockedPost.mockResolvedValue({
      data: { accessToken: 'setup-token', username: 'admin', passwordSetupRequired: true },
    } as never)
    renderLogin()

    await user.type(screen.getByPlaceholderText('Your username'), 'admin')
    await user.type(screen.getByPlaceholderText('Your password'), 'temporary-password')
    await user.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(await screen.findByText('Password setup route')).toBeInTheDocument()
    expect(mockedSetSession).toHaveBeenCalledWith({
      token: 'setup-token',
      username: 'admin',
      roles: [],
      passwordSetupRequired: true,
    })
  })

  it('shows a server error and restores the form after failed login', async () => {
    const user = userEvent.setup()
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => {})
    mockedPost.mockRejectedValue({ response: { data: { message: 'Account is locked' } } })
    renderLogin()

    await user.type(screen.getByPlaceholderText('Your username'), 'alice')
    await user.type(screen.getByPlaceholderText('Your password'), 'wrong-password')
    await user.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Account is locked')
    await waitFor(() => expect(screen.getByRole('button', { name: 'Sign in' })).toBeEnabled())
    expect(consoleError).toHaveBeenCalledOnce()
    consoleError.mockRestore()
  })

  it('shows the request error when the server provides no message', async () => {
    const user = userEvent.setup()
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => {})
    mockedPost.mockRejectedValue(new Error('Network unavailable'))
    renderLogin()

    await user.type(screen.getByPlaceholderText('Your username'), 'alice')
    await user.type(screen.getByPlaceholderText('Your password'), 'password')
    await user.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Network unavailable')
    consoleError.mockRestore()
  })
})
