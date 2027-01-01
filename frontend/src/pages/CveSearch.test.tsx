import { fireEvent, render, screen } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import apiClient from '../services/apiClient'
import { CveSearch } from './CveSearch'

vi.mock('../services/apiClient', () => ({ default: { get: vi.fn() } }))
vi.mock('antd', async () => {
  const actual = await vi.importActual<typeof import('antd')>('antd')
  return { ...actual, message: { warning: vi.fn(), error: vi.fn() } }
})

const mockedGet = vi.mocked(apiClient.get)

describe('CveSearch', () => {
  beforeEach(() => vi.clearAllMocks())

  it('starts in the empty state and does not search blank input', () => {
    render(<CveSearch />)

    expect(screen.getByText('No search performed yet.')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: /Search NVD/ }))

    expect(mockedGet).not.toHaveBeenCalled()
  })

  it('trims the query and renders search results and optional values', async () => {
    mockedGet.mockResolvedValue({ data: [
      {
        cveId: 'CVE-2026-1234', description: 'Example advisory', severity: 'HIGH',
        cvssScore: 7.5, published: '2026-02-10T00:00:00Z', lastModified: '2026-02-11T00:00:00Z',
      },
      {
        cveId: 'OSV-123', description: '', severity: '', cvssScore: null,
        published: '', lastModified: '',
      },
    ] } as never)
    render(<CveSearch />)

    fireEvent.change(screen.getByRole('textbox', { name: 'Search NVD' }), { target: { value: '  CVE-2026  ' } })
    fireEvent.click(screen.getByRole('button', { name: /Search NVD/ }))

    expect(await screen.findByText('CVE-2026-1234')).toHaveAttribute(
      'href', 'https://nvd.nist.gov/vuln/detail/CVE-2026-1234',
    )
    expect(screen.getByText('7.5')).toBeInTheDocument()
    expect(screen.getByText('Not scored')).toBeInTheDocument()
    expect(screen.getByText('No English description provided by NVD.')).toBeInTheDocument()
    expect(screen.getByText('2 records returned')).toBeInTheDocument()
    expect(mockedGet).toHaveBeenCalledWith('/api/v1/search', { params: { query: 'CVE-2026' } })
  })

  it('supports Enter key search', async () => {
    mockedGet.mockResolvedValue({ data: [] } as never)
    render(<CveSearch />)

    const input = screen.getByRole('textbox', { name: 'Search NVD' })
    fireEvent.change(input, { target: { value: 'openssl' } })
    fireEvent.keyDown(input, { key: 'Enter', code: 'Enter', charCode: 13 })

    expect(await screen.findByText('0 records returned')).toBeInTheDocument()
    expect(mockedGet).toHaveBeenCalledWith('/api/v1/search', { params: { query: 'openssl' } })
  })

  it('shows the empty results state after a failed search', async () => {
    mockedGet.mockRejectedValue(new Error('offline'))
    render(<CveSearch />)

    fireEvent.change(screen.getByRole('textbox', { name: 'Search NVD' }), { target: { value: 'CVE-2026' } })
    fireEvent.click(screen.getByRole('button', { name: /Search NVD/ }))

    expect(await screen.findByText('No matching NVD records.')).toBeInTheDocument()
    expect(screen.getByText('0 records returned')).toBeInTheDocument()
  })
})
