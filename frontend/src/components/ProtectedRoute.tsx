import React from 'react';
import { Navigate } from 'react-router-dom';
import { useSession } from '../hooks/useSession';

interface ProtectedRouteProps {
  children: React.ReactNode;
}

export const ProtectedRoute: React.FC<ProtectedRouteProps> = ({ children }) => {
  const { token, passwordSetupRequired } = useSession();

  if (!token) {
    return <Navigate to="/login" replace />;
  }

  if (passwordSetupRequired) {
    return <Navigate to="/first-login-password" replace />;
  }

  return <>{children}</>;
};

