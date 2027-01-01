import { act, renderHook } from '@testing-library/react'
import { renderToString } from 'react-dom/server'
import { beforeEach, describe, expect, it } from 'vitest'
import {
  clearSession,
  getSession,
  markSessionInitialized,
  setSession,
  updateToken,
  useSession,
} from './useSession'

describe('session store', () => {
  beforeEach(() => {
    clearSession()
  })

  it('stores a session and returns an isolated snapshot', () => {
    const roles = ['ADMIN']
    setSession({
      token: 'access-token',
      username: 'alice',
      roles,
      passwordSetupRequired: false,
    })
    roles.push('MUTATED')

    const snapshot = getSession()
    expect(snapshot).toMatchObject({
      token: 'access-token',
      username: 'alice',
      roles: ['ADMIN'],
      passwordSetupRequired: false,
      isInitialized: true,
    })

    snapshot.roles.push('MUTATED')
    expect(getSession().roles).toEqual(['ADMIN'])
  })

  it('updates the token and marks the session initialized', () => {
    setSession({
      token: null,
      username: 'alice',
      roles: [],
      passwordSetupRequired: true,
    })

    updateToken('new-token')

    expect(getSession()).toMatchObject({
      token: 'new-token',
      username: 'alice',
      passwordSetupRequired: true,
      isInitialized: true,
    })
  })

  it('marks the session initialized without changing session data', () => {
    setSession({
      token: null,
      username: null,
      roles: [],
      passwordSetupRequired: false,
    })

    markSessionInitialized()

    expect(getSession().isInitialized).toBe(true)
  })

  it('exposes login, logout, and authentication state through the hook', () => {
    const { result } = renderHook(() => useSession())

    act(() => {
      result.current.login({
        token: 'hook-token',
        username: 'bob',
        roles: ['VIEWER'],
        passwordSetupRequired: false,
      })
    })
    expect(result.current.isAuthenticated).toBe(true)
    expect(result.current.username).toBe('bob')

    result.current.roles.push('MUTATED')
    expect(getSession().roles).toEqual(['VIEWER'])

    act(() => result.current.logout())
    expect(result.current.isAuthenticated).toBe(false)
    expect(result.current.token).toBeNull()
    expect(result.current.isInitialized).toBe(true)
  })

  it('provides the current snapshot during server rendering', () => {
    function Snapshot() {
      const session = useSession()
      return <span>{session.isInitialized ? 'ready' : 'loading'}</span>
    }

    expect(renderToString(<Snapshot />)).toContain('ready')
  })
})
