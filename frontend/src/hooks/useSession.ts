import { useSyncExternalStore } from 'react';

export interface SessionState {
  token: string | null;
  username: string | null;
  roles: string[];
  passwordSetupRequired: boolean;
}

const STORAGE_KEY = 'vultracker.session';
const listeners = new Set<() => void>();

let currentState: SessionState = readState();

function readState(): SessionState {
  const raw = localStorage.getItem(STORAGE_KEY);
  if (!raw) {
    return { token: null, username: null, roles: [], passwordSetupRequired: false };
  }

  try {
    const parsed = JSON.parse(raw) as SessionState;
    return {
      token: parsed.token ?? null,
      username: parsed.username ?? null,
      roles: parsed.roles ?? [],
      passwordSetupRequired: parsed.passwordSetupRequired ?? false,
    };
  } catch {
    return { token: null, username: null, roles: [], passwordSetupRequired: false };
  }
}

function emit() {
  listeners.forEach((listener) => listener());
}

export function setSession(state: SessionState) {
  currentState = state;
  localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  emit();
}

export function clearSession() {
  currentState = { token: null, username: null, roles: [], passwordSetupRequired: false };
  localStorage.removeItem(STORAGE_KEY);
  emit();
}

export function updateToken(token: string) {
  currentState = { ...currentState, token };
  localStorage.setItem(STORAGE_KEY, JSON.stringify(currentState));
  emit();
}

export function getSession() {
  return { ...currentState, updateToken };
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
    isAuthenticated: Boolean(state.token),
    login: ({ token, username, roles, passwordSetupRequired }) => setSession({ token, username, roles, passwordSetupRequired }),
    logout: clearSession,
  };
}
