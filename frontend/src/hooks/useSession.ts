import { useSyncExternalStore } from 'react';

export interface SessionState {
  token: string | null;
  username: string | null;
  roles: string[];
  passwordSetupRequired: boolean;
  isInitialized?: boolean;
}

const listeners = new Set<() => void>();
let currentState: SessionState = { token: null, username: null, roles: [], passwordSetupRequired: false, isInitialized: false };

function emit() {
  listeners.forEach((listener) => listener());
}

export function setSession(state: SessionState) {
  currentState = { ...state, roles: [...state.roles], isInitialized: true };
  emit();
}

export function clearSession() {
  currentState = { token: null, username: null, roles: [], passwordSetupRequired: false, isInitialized: true };
  emit();
}

export function updateToken(token: string) {
  currentState = { ...currentState, token, isInitialized: true };
  emit();
}

export function markSessionInitialized() {
  currentState = { ...currentState, isInitialized: true };
  emit();
}

export function getSession() {
  return { ...currentState, roles: [...currentState.roles], updateToken };
}

export function useSession() {
  const state = useSyncExternalStore(
    (listener) => {
      listeners.add(listener);
      return () => listeners.delete(listener);
    },
    () => currentState,
    () => currentState,
  );

  return {
    ...state,
    roles: [...state.roles],
    isAuthenticated: Boolean(state.token),
    login: (session: SessionState) => setSession(session),
    logout: clearSession,
  };
}
