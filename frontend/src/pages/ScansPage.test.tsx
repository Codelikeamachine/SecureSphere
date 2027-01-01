import { act, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import apiClient from '../services/apiClient'
import { ScansPage } from './ScansPage'

const messages = vi.hoisted(() => ({
  info: vi.fn(), success: vi.fn(), error: vi.fn(), warning: vi.fn(),
}))

vi.mock('../services/apiClient', () => ({ default: { get: vi.fn(), post: vi.fn() } }))
vi.mock('antd', async () => {
  const actual = await vi.importActual<typeof import('antd')>('antd')
  const UploadProbe = Object.assign(({
    beforeUpload, onRemove, children,
  }: any) => (
    <div>
      <input aria-label="manifest file" type="file" onChange={event => {
        const file = event.currentTarget.files?.[0]
        if (file) beforeUpload?.(file)
      }} />
      <button type="button" onClick={() => onRemove?.()}>Remove manifest</button>
      {children}
    </div>
  ), { LIST_IGNORE: 'LIST_IGNORE' })
  return {
    ...actual,
    Upload: UploadProbe,
    Select: ({ value, options = [], onChange, disabled, placeholder, ...props }: any) => (
      <select aria-label={props['aria-label'] ?? placeholder ?? 'Select'} value={value ?? ''} disabled={disabled}
        onChange={event => onChange?.(Number(event.currentTarget.value))}>
        {options.map((option: any) => <option key={option.value} value={option.value}>{option.label}</option>)}
      </select>
    ),
    message: messages,
  }
})

const mockedGet = vi.mocked(apiClient.get)
const mockedPost = vi.mocked(apiClient.post)

function respondWithProduct() {
  mockedGet.mockImplementation((async (url: string) => {
    if (url === '/api/v1/organizations') return { data: [{ id: 1, name: 'Acme', role: 'OWNER' }] }
    if (url === '/api/v1/products') return { data: [{ id: 10, name: 'Portal', organizationId: 1 }] }
    if (url === '/api/v1/vulnerabilities/scan-history') return { data: [] }
    throw new Error(`Unexpected GET ${url}`)
  }) as never)
}

async function clickWithoutScanDelay(button: HTMLElement) {
  const originalSetTimeout = window.setTimeout
  window.setTimeout = ((callback: TimerHandler, delay?: number, ...args: any[]) => {
    if (delay === 1000 && typeof callback === 'function') {
      callback(...args)
      return 0
    }
    return originalSetTimeout(callback, delay, ...args)
  }) as typeof window.setTimeout
  try {
    await act(async () => {
      fireEvent.click(button)
      for (let i = 0; i < 8; i += 1) await Promise.resolve()
    })
  } finally {
    window.setTimeout = originalSetTimeout
  }
}

describe('ScansPage', () => {
  beforeEach(() => vi.clearAllMocks())

  it('loads product inventory and queues a manual dependency scan', async () => {
    respondWithProduct()
    const completed = {
      scanId: 50, status: 'COMPLETED', totalDependencies: 1, vulnerableDependencies: 1,
      results: [{ dependencyId: 70, ecosystem: 'npm', groupId: 'npm', artifactId: 'react', version: '18.0.0',
        hasVulnerability: true, vulnerabilities: [{ cveId: 'CVE-2026-1234', severity: 'HIGH', cvssScore: 7.5, safeVersion: '19.0.0' }] }],
    }
    mockedPost.mockResolvedValue({ data: { scanId: 50, status: 'QUEUED' } } as never)
    mockedGet.mockImplementation((async (url: string) => {
      if (url === '/api/v1/organizations') return { data: [{ id: 1, name: 'Acme', role: 'OWNER' }] }
      if (url === '/api/v1/products') return { data: [{ id: 10, name: 'Portal', organizationId: 1 }] }
      if (url === '/api/v1/vulnerabilities/scan-history') return { data: [] }
      if (url === '/api/v1/scan/50') return { data: completed }
      throw new Error(`Unexpected GET ${url}`)
    }) as never)
    render(<ScansPage />)

    fireEvent.click(await screen.findByText('Add dependency'))
    fireEvent.change(screen.getByLabelText('Group ID'), { target: { value: 'npm' } })
    fireEvent.change(screen.getByLabelText('Artifact ID'), { target: { value: 'react' } })
    fireEvent.change(screen.getByLabelText('Version'), { target: { value: '18.0.0' } })
    const originalSetTimeout = window.setTimeout
    window.setTimeout = ((callback: TimerHandler) => {
      if (typeof callback === 'function') callback()
      return 0
    }) as typeof window.setTimeout
    try {
      await act(async () => {
        fireEvent.click(screen.getByRole('button', { name: 'Add to inventory' }))
        await Promise.resolve()
        await Promise.resolve()
      })
    } finally {
      window.setTimeout = originalSetTimeout
    }

    await waitFor(() => expect(mockedPost).toHaveBeenCalledWith('/api/v1/scan/manual', {
      projectId: 10,
      dependencies: [{ groupId: 'npm', artifactId: 'react', version: '18.0.0' }],
    }))
    expect(mockedGet).toHaveBeenCalledWith('/api/v1/scan/50')
    expect(await screen.findByText('Analysis complete')).toBeInTheDocument()
    expect(screen.getByText('CVE-2026-1234')).toBeInTheDocument()
  })

  it('shows an empty workspace when the user has no organizations', async () => {
    mockedGet.mockResolvedValue({ data: [] } as never)
    render(<ScansPage />)

    expect(await screen.findByText('Create a product before starting a scan.')).toBeInTheDocument()
    expect(screen.getByText('No scans recorded yet.')).toBeInTheDocument()
  })

  it('handles workspace loading failure without showing the scan form', async () => {
    mockedGet.mockRejectedValue(new Error('offline'))
    render(<ScansPage />)

    expect(await screen.findByText('Create a product before starting a scan.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Add to inventory' })).not.toBeInTheDocument()
    expect(messages.error).toHaveBeenCalledWith('Could not load scan workspace data.')
  })

  it('reports product and history loading errors', async () => {
    mockedGet.mockImplementation((async (url: string) => {
      if (url === '/api/v1/organizations') return { data: [{ id: 1, name: 'Acme', role: 'OWNER' }] }
      throw new Error('offline')
    }) as never)
    render(<ScansPage />)

    expect(await screen.findByText('Create a product before starting a scan.')).toBeInTheDocument()
    await waitFor(() => expect(messages.error).toHaveBeenCalledWith('Could not load products for this organization.'))
    expect(messages.error).toHaveBeenCalledWith('Could not refresh scan history.')
  })

  it('rejects unsupported manifests, accepts a Maven manifest, and shows completed results', async () => {
    respondWithProduct()
    mockedPost.mockResolvedValue({ data: { scanId: 51, status: 'QUEUED' } } as never)
    mockedGet.mockImplementation((async (url: string) => {
      if (url === '/api/v1/organizations') return { data: [{ id: 1, name: 'Acme', role: 'OWNER' }] }
      if (url === '/api/v1/products') return { data: [{ id: 10, name: 'Portal', organizationId: 1 }] }
      if (url === '/api/v1/vulnerabilities/scan-history') return { data: [] }
      if (url === '/api/v1/scan/51') return { data: {
        scanId: 51, status: 'COMPLETED', totalDependencies: 1, vulnerableDependencies: 0, results: [],
      } }
      throw new Error(`Unexpected GET ${url}`)
    }) as never)
    render(<ScansPage />)
    await screen.findByText('Recent scan activity')

    const input = screen.getByLabelText('manifest file')
    fireEvent.change(input, { target: { files: [new File(['nope'], 'notes.txt', { type: 'text/plain' })] } })
    expect(messages.error).toHaveBeenCalledWith('Choose pom.xml, package-lock.json, or requirements.txt.')
    fireEvent.change(input, { target: { files: [new File(['<project/>'], 'pom.xml', { type: 'text/xml' })] } })
    const scanButton = screen.getByRole('button', { name: /Scan dependencies/ })
    await waitFor(() => expect(scanButton).toBeEnabled())
    await clickWithoutScanDelay(scanButton)

    await waitFor(() => expect(mockedPost).toHaveBeenCalledWith('/api/v1/scan/upload-pom', expect.any(FormData), {
      headers: { 'Content-Type': 'multipart/form-data' },
    }))
    expect(await screen.findByText('Analysis complete')).toBeInTheDocument()
    expect(screen.getByText('No matching advisory returned')).toBeInTheDocument()
    expect(messages.success).toHaveBeenCalledWith('Scan complete: 1 dependencies checked, 0 with advisories.')
  })

  it('handles failed manual scans and reports the server message', async () => {
    respondWithProduct()
    mockedPost.mockResolvedValue({ data: { scanId: 52, status: 'QUEUED' } } as never)
    mockedGet.mockImplementation((async (url: string) => {
      if (url === '/api/v1/organizations') return { data: [{ id: 1, name: 'Acme', role: 'OWNER' }] }
      if (url === '/api/v1/products') return { data: [{ id: 10, name: 'Portal', organizationId: 1 }] }
      if (url === '/api/v1/vulnerabilities/scan-history') return { data: [] }
      if (url === '/api/v1/scan/52') return { data: {
        scanId: 52, status: 'FAILED', errorMessage: 'OSV is unavailable', totalDependencies: 0,
        vulnerableDependencies: 0, results: [],
      } }
      throw new Error(`Unexpected GET ${url}`)
    }) as never)
    render(<ScansPage />)
    fireEvent.click(await screen.findByText('Add dependency'))
    fireEvent.change(screen.getByLabelText('Group ID'), { target: { value: 'npm' } })
    fireEvent.change(screen.getByLabelText('Artifact ID'), { target: { value: 'react' } })
    fireEvent.change(screen.getByLabelText('Version'), { target: { value: '18.0.0' } })
    await clickWithoutScanDelay(screen.getByRole('button', { name: 'Add to inventory' }))
    await waitFor(() => expect(messages.error).toHaveBeenCalledWith('OSV is unavailable'))
  })

  it('reports manual submission failures and allows organization history refresh', async () => {
    mockedGet.mockImplementation((async (url: string) => {
      if (url === '/api/v1/organizations') return { data: [
        { id: 1, name: 'Acme', role: 'OWNER' }, { id: 2, name: 'Beta', role: 'OWNER' },
      ] }
      if (url === '/api/v1/products') return { data: [{ id: 20, name: 'Beta product', organizationId: 2 }] }
      if (url === '/api/v1/vulnerabilities/scan-history') throw new Error('history unavailable')
      throw new Error(`Unexpected GET ${url}`)
    }) as never)
    mockedPost.mockRejectedValue({ response: { data: { message: 'Invalid dependency version' } } })
    render(<ScansPage />)

    const organization = await screen.findByLabelText('Organization')
    fireEvent.change(organization, { target: { value: '2' } })
    await screen.findByText('Beta product')
    fireEvent.click(screen.getByText('Add dependency'))
    fireEvent.change(screen.getByLabelText('Group ID'), { target: { value: 'npm' } })
    fireEvent.change(screen.getByLabelText('Artifact ID'), { target: { value: 'react' } })
    fireEvent.change(screen.getByLabelText('Version'), { target: { value: '18.0.0' } })
    await clickWithoutScanDelay(screen.getByRole('button', { name: 'Add to inventory' }))
    await waitFor(() => expect(messages.error).toHaveBeenCalledWith('Invalid dependency version'))
    expect(messages.error).toHaveBeenCalledWith('Could not refresh scan history.')
    fireEvent.click(screen.getByRole('button', { name: 'Refresh scan history' }))
    await waitFor(() => expect(mockedGet).toHaveBeenCalledWith('/api/v1/vulnerabilities/scan-history', {
      params: { organizationId: 2 },
    }))
  })
})
