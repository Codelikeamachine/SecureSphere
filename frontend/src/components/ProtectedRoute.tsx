import React from 'react';
import { Navigate } from 'react-router-dom';
import { Spin } from 'antd';
import { useSession } from '../hooks/useSession';

interface ProtectedRouteProps {
  children: React.ReactNode;
}

export const ProtectedRoute: React.FC<ProtectedRouteProps> = ({ children }) => {
  const { token, passwordSetupRequired, isInitialized } = useSession();

  if (!isInitialized) return <div className="flex min-h-screen items-center justify-center"><Spin size="large" /></div>;

  if (!token) {
    return <Navigate to="/login" replace />;
  }

  if (passwordSetupRequired) {
    return <Navigate to="/first-login-password" replace />;
  }

  return <>{children}</>;
};

