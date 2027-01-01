import React, { lazy, Suspense, useEffect } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { Spin } from 'antd';
import { ProtectedRoute } from './components/ProtectedRoute';
import { Header } from './components/Header';
import apiClient from './services/apiClient';
import { setSession, markSessionInitialized } from './hooks/useSession';

const LoginPage = lazy(() => import('./pages/LoginPage').then(module => ({ default: module.LoginPage })));
const RegisterPage = lazy(() => import('./pages/RegisterPage').then(module => ({ default: module.RegisterPage })));
const FirstLoginPasswordPage = lazy(() => import('./pages/FirstLoginPasswordPage').then(module => ({ default: module.FirstLoginPasswordPage })));
const Dashboard = lazy(() => import('./pages/Dashboard').then(module => ({ default: module.Dashboard })));
const Vulnerabilities = lazy(() => import('./pages/Vulnerabilities').then(module => ({ default: module.Vulnerabilities })));
const AdminUsersPage = lazy(() => import('./pages/AdminUsersPage').then(module => ({ default: module.AdminUsersPage })));
const CveSearch = lazy(() => import('./pages/CveSearch').then(module => ({ default: module.CveSearch })));
const ScansPage = lazy(() => import('./pages/ScansPage').then(module => ({ default: module.ScansPage })));

class AppErrorBoundary extends React.Component<React.PropsWithChildren, { failed: boolean }> {
  state = { failed: false };

  static getDerivedStateFromError() {
    return { failed: true };
  }

  render() {
    if (this.state.failed) {
      return (
        <div className="flex min-h-screen items-center justify-center bg-slate-50 p-6" role="alert">
          <section className="w-full max-w-lg rounded-2xl border border-slate-200 bg-white p-8 text-center shadow-sm">
            <h1 className="text-xl font-semibold text-slate-900">This page could not be loaded</h1>
            <p className="mt-3 text-sm leading-6 text-slate-600">
              Check your connection and try again. Your work has not been changed.
            </p>
            <button
              type="button"
              className="mt-6 rounded-lg bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-600 focus:ring-offset-2"
              onClick={() => window.location.reload()}
            >
              Reload page
            </button>
          </section>
        </div>
      );
    }
    return this.props.children;
  }
}

const LoadingSpinner = () => (
  <div className="flex items-center justify-center min-h-screen">
    <Spin size="large" />
  </div>
);

let sessionBootstrap: Promise<void> | undefined;

export default function App() {
  useEffect(() => {
    let active = true;
    sessionBootstrap ??= apiClient.post('/api/v1/auth/refresh').then(({ data }) => {
      if (data.accessToken) setSession({
        token: data.accessToken, username: data.username ?? null, roles: data.roles ?? [],
        passwordSetupRequired: Boolean(data.passwordSetupRequired), isInitialized: true,
      });
    }).catch(() => undefined).finally(() => markSessionInitialized());
    sessionBootstrap.then(() => { if (active) markSessionInitialized(); });
    return () => { active = false; };
  }, []);
  const withWorkspace = (page: React.ReactNode) => (
    <ProtectedRoute>
      <Header>{page}</Header>
    </ProtectedRoute>
  );

  return (
    <AppErrorBoundary>
      <BrowserRouter>
        <Suspense fallback={<LoadingSpinner />}>
          <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/first-login-password" element={<FirstLoginPasswordPage />} />
          
          <Route
            path="/dashboard"
            element={withWorkspace(<Dashboard />)}
          />
          <Route
            path="/vulnerabilities"
            element={withWorkspace(<Vulnerabilities />)}
          />
          <Route
            path="/scans"
            element={withWorkspace(<ScansPage />)}
          />
          <Route
            path="/admin/users"
            element={withWorkspace(<AdminUsersPage />)}
          />
          <Route
            path="/cve-search"
            element={withWorkspace(<CveSearch />)}
          />

          <Route path="/" element={<Navigate to="/dashboard" replace />} />
          <Route path="*" element={<Navigate to="/dashboard" replace />} />
          </Routes>
        </Suspense>
      </BrowserRouter>
    </AppErrorBoundary>
  );
}
