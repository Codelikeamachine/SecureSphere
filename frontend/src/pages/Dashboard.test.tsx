import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import apiClient from '../services/apiClient'
import { Dashboard } from './Dashboard'

vi.mock('../services/apiClient', () => ({ default: { get: vi.fn(), post: vi.fn() } }))
vi.mock('antd', async () => {
  const actual = await vi.importActual<typeof import('antd')>('antd')
  return { ...actual, message: { success: vi.fn(), error: vi.fn() } }
})

const mockedGet = vi.mocked(apiClient.get)
const mockedPost = vi.mocked(apiClient.post)

function renderDashboard() {
  return render(
    <MemoryRouter initialEntries={['/dashboard']}>
      <Routes>
        <Route path="/dashboard" element={<Dashboard />} />
        <Route path="/scans" element={<p>Scans route</p>} />
      </Routes>
    </MemoryRouter>,
  )
}

function respondWith({
  organizations = [{ id: 1, name: 'Acme', role: 'OWNER' }],
  products = [{ id: 10, name: 'Portal', description: 'Customer portal', organizationId: 1, createdAt: '2026-05-01T00:00:00Z' }],
  scans = [{ id: 20, scannedAt: '2026-05-02T00:00:00Z' }],
  findings = [
    { id: 30, severity: 'CRITICAL', status: 'OPEN' },
    { id: 31, severity: 'HIGH', status: 'RESOLVED' },
    { id: 32, severity: 'CRITICAL', status: 'RISK_ACCEPTED' },
  ],
}: {
  organizations?: unknown[]
  products?: unknown[]
  scans?: unknown[]
  findings?: unknown[]
} = {}) {
  mockedGet.mockImplementation((async (url: string) => {
    if (url === '/api/v1/organizations') return { data: organizations }
    if (url === '/api/v1/products') return { data: products }
    if (url === '/api/v1/vulnerabilities/scan-history') return { data: scans }
    if (url === '/api/v1/vulnerabilities') return { data: findings }
    throw new Error(`Unexpected GET ${url}`)
  }) as never)
}

describe('Dashboard', () => {
  beforeEach(() => vi.clearAllMocks())

  it('loads organization inventory and calculates active finding counts', async () => {
    respondWith()
    renderDashboard()

    expect(await screen.findByText('Portal')).toBeInTheDocument()
    expect(screen.getByText('Acme')).toBeInTheDocument()
    expect(screen.getByText('Customer portal')).toBeInTheDocument()
    expect(screen.getByText('Open findings').nextElementSibling).toHaveTextContent('1')
    expect(screen.getByText('Critical findings').nextElementSibling).toHaveTextContent('1')
    expect(screen.getByText('Your dependency analyses').nextElementSibling).toHaveTextContent('1')

    fireEvent.click(screen.getByRole('button', { name: /Analyze dependencies/ }))
    expect(await screen.findByText('Scans route')).toBeInTheDocument()
  })

  it('shows the no-membership guidance and skips organization-scoped requests', async () => {
    respondWith({ organizations: [], products: [], scans: [], findings: [] })
    renderDashboard()

    expect(await screen.findByText('No organization membership found')).toBeInTheDocument()
    expect(mockedGet).toHaveBeenCalledTimes(1)
  })

  it('shows an empty product state for viewers without product management access', async () => {
    respondWith({ organizations: [{ id: 1, name: 'Acme', role: 'VIEWER' }], products: [], scans: [], findings: [] })
    renderDashboard()

    expect(await screen.findByText('No products registered yet')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Add product' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Register your first product' })).not.toBeInTheDocument()
  })

  it('creates a product for the selected organization and reloads inventory', async () => {
    const product = { id: 11, name: 'Reports', description: 'Reporting', organizationId: 1, createdAt: '2026-05-03T00:00:00Z' }
    let productReads = 0
    mockedGet.mockImplementation((async (url: string) => {
      if (url === '/api/v1/organizations') return { data: [{ id: 1, name: 'Acme', role: 'OWNER' }] }
      if (url === '/api/v1/products') return { data: productReads++ === 0 ? [] : [product] }
      if (url === '/api/v1/vulnerabilities/scan-history') return { data: [] }
      if (url === '/api/v1/vulnerabilities') return { data: [] }
      throw new Error(`Unexpected GET ${url}`)
    }) as never)
    mockedPost.mockResolvedValue({ data: product } as never)
    renderDashboard()

    fireEvent.click(await screen.findByText('Add product'))
    fireEvent.change(screen.getByLabelText('Product name'), { target: { value: 'Reports' } })
    fireEvent.change(screen.getByLabelText('Description'), { target: { value: 'Reporting' } })
    fireEvent.click(screen.getByRole('button', { name: 'Create product' }))

    await waitFor(() => expect(mockedPost).toHaveBeenCalledWith('/api/v1/products', {
      name: 'Reports', description: 'Reporting', organizationId: 1,
    }))
    expect(await screen.findByText('Reports')).toBeInTheDocument()
  })

  it('handles organization and product loading failures without crashing', async () => {
    mockedGet.mockRejectedValueOnce(new Error('offline'))
    renderDashboard()
    expect(await screen.findByText('No organization membership found')).toBeInTheDocument()

    vi.clearAllMocks()
    mockedGet.mockImplementation((async (url: string) => {
      if (url === '/api/v1/organizations') return { data: [{ id: 1, name: 'Acme', role: 'SECURITY' }] }
      if (url === '/api/v1/products') throw new Error('unavailable')
      if (url === '/api/v1/vulnerabilities/scan-history') throw new Error('unavailable')
      if (url === '/api/v1/vulnerabilities') throw new Error('unavailable')
      throw new Error(`Unexpected GET ${url}`)
    }) as never)
    renderDashboard()
    expect(await screen.findByText('No products registered yet')).toBeInTheDocument()
  })
})
