import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { clearSession, setSession } from '../hooks/useSession'
import apiClient from '../services/apiClient'
import { Header } from './Header'

vi.mock('../services/apiClient', () => ({ default: { get: vi.fn(), post: vi.fn() } }))
vi.mock('antd', async () => {
  const actual = await vi.importActual<typeof import('antd')>('antd')
  return { ...actual, message: { error: vi.fn() } }
})

const mockedGet = vi.mocked(apiClient.get)
const mockedPost = vi.mocked(apiClient.post)

function renderWorkspace() {
  return render(
    <MemoryRouter initialEntries={['/dashboard']}>
      <Routes>
        <Route path="/dashboard" element={<Header><p>Dashboard route</p></Header>} />
        <Route path="/vulnerabilities" element={<Header><p>Findings route</p></Header>} />
        <Route path="/login" element={<p>Login route</p>} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('Header', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    clearSession()
    setSession({ token: 'token', username: 'alice', roles: ['OWNER'], passwordSetupRequired: false })
    mockedGet.mockResolvedValue({ data: [{ role: 'OWNER' }] } as never)
  })

  it('renders the workspace, current user, children, and owner navigation', async () => {
    renderWorkspace()

    expect(screen.getByText('Dashboard route')).toBeInTheDocument()
    expect(screen.getByText('alice')).toBeInTheDocument()
    expect(await screen.findByText('Team members')).toBeInTheDocument()
    expect(screen.getByText('CVE explorer')).toBeInTheDocument()
  })

  it('hides team navigation when the user cannot manage members', async () => {
    mockedGet.mockResolvedValue({ data: [{ role: 'VIEWER' }] } as never)
    renderWorkspace()

    await waitFor(() => expect(mockedGet).toHaveBeenCalledWith('/api/v1/organizations'))
    expect(screen.queryByText('Team members')).not.toBeInTheDocument()
    expect(screen.getByText('Findings & scan activity')).toBeInTheDocument()
  })

  it('navigates when a workspace menu item is selected', async () => {
    renderWorkspace()

    fireEvent.click(screen.getByText('Findings & scan activity'))

    expect(await screen.findByText('Findings route')).toBeInTheDocument()
  })

  it('clears the session and navigates to login even when logout request fails', async () => {
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => {})
    mockedPost.mockRejectedValue(new Error('offline'))
    renderWorkspace()

    fireEvent.click(screen.getByRole('button', { name: /Sign out/ }))

    expect(await screen.findByText('Login route')).toBeInTheDocument()
    expect(mockedPost).toHaveBeenCalledWith('/api/v1/auth/signout')
    expect(consoleError).toHaveBeenCalledOnce()
    consoleError.mockRestore()
  })

  it('keeps the workspace visible when permission loading fails', async () => {
    mockedGet.mockRejectedValue(new Error('offline'))
    renderWorkspace()

    expect(screen.getByText('Dashboard route')).toBeInTheDocument()
    await waitFor(() => expect(mockedGet).toHaveBeenCalled())
    expect(screen.queryByText('Team members')).not.toBeInTheDocument()
  })
})
