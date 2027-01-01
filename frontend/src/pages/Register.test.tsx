import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import apiClient from '../services/apiClient'
import { Register } from './Register'

vi.mock('../services/apiClient', () => ({ default: { post: vi.fn() } }))
vi.mock('antd', async () => {
  const actual = await vi.importActual<typeof import('antd')>('antd')
  return { ...actual, message: { success: vi.fn(), error: vi.fn() } }
})

const mockedPost = vi.mocked(apiClient.post)

function renderRegister() {
  return render(
    <MemoryRouter initialEntries={['/register']}>
      <Routes>
        <Route path="/register" element={<Register />} />
        <Route path="/login" element={<p>Login destination</p>} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('legacy Register page', () => {
  beforeEach(() => vi.clearAllMocks())

  it('submits valid account details and navigates to login', async () => {
    mockedPost.mockResolvedValue({ data: {} } as never)
    renderRegister()
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'alice' } })
    fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'alice@example.test' } })
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'secret1' } })
    fireEvent.change(screen.getByLabelText('Confirm Password'), { target: { value: 'secret1' } })
    fireEvent.click(screen.getByRole('button', { name: 'Register' }))

    expect(await screen.findByText('Login destination')).toBeInTheDocument()
    expect(mockedPost).toHaveBeenCalledWith('/api/auth/register', {
      username: 'alice', email: 'alice@example.test', password: 'secret1',
    })
  })

  it('does not submit mismatched passwords', async () => {
    renderRegister()
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'alice' } })
    fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'alice@example.test' } })
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'secret1' } })
    fireEvent.change(screen.getByLabelText('Confirm Password'), { target: { value: 'different' } })
    fireEvent.click(screen.getByRole('button', { name: 'Register' }))

    expect(await screen.findByText('Passwords do not match')).toBeInTheDocument()
    expect(mockedPost).not.toHaveBeenCalled()
  })

  it('keeps the user on the form when the server rejects registration', async () => {
    mockedPost.mockRejectedValue({ response: { data: { message: 'Email is already registered' } } })
    renderRegister()
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'alice' } })
    fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'alice@example.test' } })
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'secret1' } })
    fireEvent.change(screen.getByLabelText('Confirm Password'), { target: { value: 'secret1' } })
    fireEvent.click(screen.getByRole('button', { name: 'Register' }))

    await waitFor(() => expect(mockedPost).toHaveBeenCalledOnce())
    expect(screen.getByRole('button', { name: 'Register' })).toBeInTheDocument()
  })
})
