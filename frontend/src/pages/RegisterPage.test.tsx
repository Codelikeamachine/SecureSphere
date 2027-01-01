import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import apiClient from '../services/apiClient'
import { RegisterPage } from './RegisterPage'

vi.mock('../services/apiClient', () => ({ default: { post: vi.fn() } }))
vi.mock('antd', async () => {
  const actual = await vi.importActual<typeof import('antd')>('antd')
  return { ...actual, message: { success: vi.fn(), error: vi.fn() } }
})

const mockedPost = vi.mocked(apiClient.post)

function renderRegistration() {
  return render(
    <MemoryRouter initialEntries={['/register']}>
      <Routes>
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/login" element={<p>Login route</p>} />
      </Routes>
    </MemoryRouter>,
  )
}

function fillRegistration(confirmPassword = 'secure-password') {
  fireEvent.change(screen.getByPlaceholderText('e.g. Northstar Labs'), { target: { value: 'Northstar Labs' } })
  fireEvent.change(screen.getByPlaceholderText('Choose a username'), { target: { value: 'alice' } })
  fireEvent.change(screen.getByPlaceholderText('you@company.com'), { target: { value: 'alice@example.test' } })
  fireEvent.change(screen.getByPlaceholderText('Create a password'), { target: { value: 'secure-password' } })
  fireEvent.change(screen.getByPlaceholderText('Confirm your password'), { target: { value: confirmPassword } })
}

describe('RegisterPage', () => {
  beforeEach(() => vi.clearAllMocks())

  it('renders registration fields and a sign-in link', () => {
    renderRegistration()

    expect(screen.getByRole('heading', { name: 'Create your organization' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Sign in' })).toHaveAttribute('href', '/login')
    expect(screen.getByPlaceholderText('you@company.com')).toBeInTheDocument()
  })

  it('rejects mismatched confirmation passwords without submitting', async () => {
    const user = userEvent.setup()
    renderRegistration()

    fillRegistration('not-the-same-password')
    await user.click(screen.getByRole('button', { name: 'Create organization' }))

    expect(await screen.findByText('Passwords do not match')).toBeInTheDocument()
    expect(mockedPost).not.toHaveBeenCalled()
  })

  it('validates email and required identity fields', async () => {
    const user = userEvent.setup()
    renderRegistration()

    await user.click(screen.getByRole('button', { name: 'Create organization' }))

    expect(await screen.findByText('Enter your organization name')).toBeInTheDocument()
    expect(screen.getByText('Choose a username')).toBeInTheDocument()
    expect(screen.getByText('Enter your email address')).toBeInTheDocument()
    expect(mockedPost).not.toHaveBeenCalled()
  })

  it('submits registration and routes to login', async () => {
    const user = userEvent.setup()
    mockedPost.mockResolvedValue({ data: {} } as never)
    renderRegistration()

    fillRegistration()
    await user.click(screen.getByRole('button', { name: 'Create organization' }))

    expect(await screen.findByText('Login route')).toBeInTheDocument()
    expect(mockedPost).toHaveBeenCalledWith('/api/v1/auth/register', {
      organizationName: 'Northstar Labs',
      username: 'alice',
      email: 'alice@example.test',
      password: 'secure-password',
      confirmPassword: 'secure-password',
    })
  })

  it('shows server-side registration errors', async () => {
    const user = userEvent.setup()
    mockedPost.mockRejectedValue({ response: { data: { message: 'Username already exists' } } })
    renderRegistration()

    fillRegistration()
    await user.click(screen.getByRole('button', { name: 'Create organization' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Username already exists')
  })
})
