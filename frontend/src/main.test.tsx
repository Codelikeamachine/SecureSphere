import { beforeEach, describe, expect, it, vi } from 'vitest'

const { createRootMock, renderMock } = vi.hoisted(() => ({
  createRootMock: vi.fn(),
  renderMock: vi.fn(),
}))

vi.mock('react-dom/client', () => ({
  default: { createRoot: createRootMock },
}))
vi.mock('./App.tsx', () => ({ default: () => <p>Mock application</p> }))
vi.mock('./index.css', () => ({}))

describe('frontend entry point', () => {
  beforeEach(() => {
    document.body.innerHTML = '<div id="root"></div>'
    createRootMock.mockReturnValue({ render: renderMock })
  })

  it('mounts the strict application tree at the root element', async () => {
    await import('./main')

    expect(createRootMock).toHaveBeenCalledWith(document.getElementById('root'))
    expect(renderMock).toHaveBeenCalledOnce()
  })
})
