import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import apiClient from '../services/apiClient'
import { AdminUsersPage } from './AdminUsersPage'

vi.mock('../services/apiClient', () => ({ default: { get: vi.fn(), post: vi.fn(), patch: vi.fn(), delete: vi.fn() } }))
vi.mock('antd', async () => {
  const actual = await vi.importActual<typeof import('antd')>('antd')
  return {
    ...actual,
    Select: ({ value, options = [], onChange, mode, ...props }: any) => (
      <select
        aria-label={props['aria-label'] ?? `select-${Array.isArray(value) ? 'multiple' : value ?? 'empty'}`}
        multiple={mode === 'multiple'}
        value={Array.isArray(value) ? value.map(String) : value == null ? '' : String(value)}
        onChange={(event) => {
          const selected = mode === 'multiple'
            ? Array.from(event.currentTarget.selectedOptions).map((item) => item.value)
            : event.currentTarget.value
          const resolve = (raw: string) => options.find((item: any) => String(item.value) === raw)?.value ?? raw
          onChange?.(Array.isArray(selected) ? selected.map(resolve) : resolve(selected))
        }}
      >
        {options.map((option: any) => <option key={option.value} value={String(option.value)}>{option.label}</option>)}
      </select>
    ),
    message: { success: vi.fn(), error: vi.fn() },
  }
})

const mockedGet = vi.mocked(apiClient.get)
const mockedPost = vi.mocked(apiClient.post)
const mockedPatch = vi.mocked(apiClient.patch)

function respondAsOwner() {
  const members = [
    { userId: 1, username: 'owner', email: 'owner@example.test', role: 'OWNER' },
    { userId: 2, username: 'dev', email: 'dev@example.test', role: 'DEVELOPER' },
  ]
  mockedGet.mockImplementation((async (url: string) => {
    if (url === '/api/v1/organizations') return { data: [{ id: 10, name: 'Acme', role: 'OWNER' }] }
    if (url === '/api/v1/organizations/10/members') return { data: members }
    if (url === '/api/v1/products') return { data: [{ id: 20, name: 'Portal' }] }
    if (url === '/api/v1/products/20/members') return { data: [2] }
    throw new Error(`Unexpected GET ${url}`)
  }) as never)
  return members
}

describe('AdminUsersPage', () => {
  beforeEach(() => vi.clearAllMocks())

  it('loads organization members and product assignments for an owner', async () => {
    respondAsOwner()
    render(<AdminUsersPage />)

    await waitFor(() => expect(mockedGet).toHaveBeenCalledWith('/api/v1/organizations/10/members'))
    expect(await screen.findByText('dev@example.test')).toBeInTheDocument()
    expect(screen.getByText('Product access')).toBeInTheDocument()
    expect(screen.getByText('Portal')).toBeInTheDocument()
    expect(mockedGet).toHaveBeenCalledWith('/api/v1/products/20/members')
  })

  it('adds a registered member and applies a role change', async () => {
    const members = respondAsOwner()
    mockedPost.mockResolvedValue({ data: { userId: 3, username: 'newdev', email: 'new@example.test', role: 'DEVELOPER' } } as never)
    mockedPatch.mockResolvedValue({ data: {} } as never)
    render(<AdminUsersPage />)

    const memberEmail = await screen.findByLabelText('Member email')
    fireEvent.change(memberEmail, { target: { value: ' new@example.test ' } })
    fireEvent.click(screen.getByRole('button', { name: 'Add member' }))
    expect(await screen.findByText('new@example.test')).toBeInTheDocument()
    expect(mockedPost).toHaveBeenCalledWith('/api/v1/organizations/10/members', {
      email: 'new@example.test', role: 'DEVELOPER',
    })

    const devRow = screen.getByText('dev@example.test').closest('tr')
    expect(devRow).not.toBeNull()
    fireEvent.change(within(devRow as HTMLElement).getByLabelText('select-DEVELOPER'), {
      target: { value: 'SECURITY' },
    })
    expect(mockedPatch).toHaveBeenCalledWith('/api/v1/organizations/10/members/2/role', { role: 'SECURITY' })
    expect(members).toHaveLength(2)
  })

  it('keeps viewers read-only and handles membership loading errors', async () => {
    mockedGet.mockImplementation((async (url: string) => {
      if (url === '/api/v1/organizations') return { data: [{ id: 10, name: 'Acme', role: 'VIEWER' }] }
      if (url === '/api/v1/organizations/10/members') return { data: [{ userId: 2, username: 'dev', email: 'dev@example.test', role: 'DEVELOPER' }] }
      throw new Error(`Unexpected GET ${url}`)
    }) as never)
    const view = render(<AdminUsersPage />)
    expect(await screen.findByText('dev@example.test')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Add member' })).not.toBeInTheDocument()
    expect(mockedGet).not.toHaveBeenCalledWith('/api/v1/products', expect.anything())
    view.unmount()

    vi.clearAllMocks()
    mockedGet.mockRejectedValue(new Error('offline'))
    render(<AdminUsersPage />)
    expect(await screen.findByText('No organization membership found.')).toBeInTheDocument()
  })
})
