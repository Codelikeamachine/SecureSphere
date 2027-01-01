import { fireEvent, render, screen, within } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import apiClient from '../services/apiClient'
import { clearSession, setSession } from '../hooks/useSession'
import { Vulnerabilities } from './Vulnerabilities'

vi.mock('../services/apiClient', () => ({ default: { get: vi.fn(), post: vi.fn(), patch: vi.fn() } }))
vi.mock('antd', async () => {
  const actual = await vi.importActual<typeof import('antd')>('antd')
  return {
    ...actual,
    Select: ({ value, options = [], onChange, ...props }: any) => (
      <select
        aria-label={props['aria-label'] ?? `select-${value ?? 'empty'}`}
        value={value == null ? '' : String(value)}
        disabled={props.disabled}
        onChange={(event) => {
          const raw = event.currentTarget.value
          onChange?.(options.find((item: any) => String(item.value) === raw)?.value ?? raw)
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

const finding = {
  id: 5, organizationId: 10, productId: 20, productName: 'Portal', ecosystem: 'npm',
  packageName: 'react', installedVersion: '18.0.0', cveId: 'CVE-2026-1234',
  description: 'Example advisory', severity: 'HIGH', cvssScore: 7.5, fixedVersion: '19.0.0',
  status: 'OPEN', assignedUserId: 2, assignedUsername: 'dev', firstDetectedAt: '2026-05-01T00:00:00Z',
  detected: true,
}

function respond(role = 'OWNER') {
  const members = [
    { userId: 2, username: 'dev', role: 'DEVELOPER' },
    { userId: 3, username: 'security', role: 'SECURITY' },
    { userId: 4, username: 'viewer', role: 'VIEWER' },
  ]
  mockedGet.mockImplementation((async (url: string) => {
    if (url === '/api/v1/organizations') return { data: [{ id: 10, name: 'Acme', role }] }
    if (url === '/api/v1/vulnerabilities') return { data: [finding] }
    if (url === '/api/v1/organizations/10/members') return { data: members }
    throw new Error(`Unexpected GET ${url}`)
  }) as never)
  return members
}

describe('Vulnerabilities', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    clearSession()
  })

  it('loads organization findings and assignment choices for a security role', async () => {
    respond('SECURITY')
    render(<Vulnerabilities />)

    expect(await screen.findByText('CVE-2026-1234')).toBeInTheDocument()
    expect(screen.getByText('react')).toBeInTheDocument()
    expect(screen.getByText('Portal')).toBeInTheDocument()
    expect(mockedGet).toHaveBeenCalledWith('/api/v1/organizations/10/members')
    expect(screen.getByLabelText('select-OPEN')).toBeInTheDocument()
  })

  it('updates finding status and assignment with organization-scoped API calls', async () => {
    const members = respond()
    mockedPatch.mockResolvedValue({ data: {} } as never)
    mockedPost.mockResolvedValue({ data: { ...finding, assignedUserId: 3, assignedUsername: 'security' } } as never)
    render(<Vulnerabilities />)

    const row = (await screen.findByText('CVE-2026-1234')).closest('tr') as HTMLElement
    fireEvent.change(within(row).getByLabelText('select-OPEN'), { target: { value: 'IN_PROGRESS' } })
    expect(mockedPatch).toHaveBeenCalledWith('/api/v1/vulnerabilities/5/status', { status: 'IN_PROGRESS' }, { params: { organizationId: 10 } })

    fireEvent.change(within(row).getByLabelText('select-2'), { target: { value: '3' } })
    expect(mockedPost).toHaveBeenCalledWith('/api/v1/vulnerabilities/5/assign', { userId: 3 }, { params: { organizationId: 10 } })
    expect(members).toHaveLength(3)
  })

  it('leaves viewer status controls disabled and hides assignment controls', async () => {
    respond('VIEWER')
    setSession({ token: 'viewer-token', username: 'viewer', roles: [], passwordSetupRequired: false })
    render(<Vulnerabilities />)

    const row = (await screen.findByText('CVE-2026-1234')).closest('tr') as HTMLElement
    expect(within(row).getByLabelText('select-OPEN')).toBeDisabled()
    expect(within(row).getByText('dev')).toBeInTheDocument()
    expect(mockedGet).not.toHaveBeenCalledWith('/api/v1/organizations/10/members')
  })

  it('allows the assigned developer to update their own finding', async () => {
    respond('DEVELOPER')
    setSession({ token: 'developer-token', username: 'dev', roles: [], passwordSetupRequired: false })
    render(<Vulnerabilities />)

    const row = (await screen.findByText('CVE-2026-1234')).closest('tr') as HTMLElement
    expect(within(row).getByLabelText('select-OPEN')).toBeEnabled()
  })

  it('renders an empty organization state after load failure', async () => {
    mockedGet.mockRejectedValue(new Error('offline'))
    render(<Vulnerabilities />)

    expect(await screen.findByText('No findings recorded for this organization yet. Run a dependency scan to check its products.')).toBeInTheDocument()
  })
})
