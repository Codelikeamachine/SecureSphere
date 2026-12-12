import React, { Suspense, useEffect } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { Spin } from 'antd';
import { LoginPage } from './pages/LoginPage';
import { RegisterPage } from './pages/RegisterPage';
import { FirstLoginPasswordPage } from './pages/FirstLoginPasswordPage';
import { Dashboard } from './pages/Dashboard';
import { Vulnerabilities } from './pages/Vulnerabilities';
import { AdminUsersPage } from './pages/AdminUsersPage';
import { CveSearch } from './pages/CveSearch';
import { ScansPage } from './pages/ScansPage';
import { ProtectedRoute } from './components/ProtectedRoute';
import { Header } from './components/Header';
import apiClient from './services/apiClient';
import { setSession, markSessionInitialized } from './hooks/useSession';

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
  );
}
