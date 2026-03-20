import React from 'react';
import { Layout, Menu, Button, Dropdown, Space } from 'antd';
import { LogoutOutlined, UserOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import { useSession, clearSession } from '../hooks/useSession';
import apiClient from '../services/apiClient';
import type { MenuProps } from 'antd';

const { Header: LayoutHeader } = Layout;

export const Header: React.FC = () => {
  const navigate = useNavigate();
  const { username, token } = useSession();
  const isAuthenticated = !!token;

  const handleLogout = async () => {
    try {
      await apiClient.post('/api/v1/auth/logout');
    } catch (error: any) {
      console.error('Logout error:', error);
    } finally {
      clearSession();
      navigate('/login');
    }
  };

  const menuItems: MenuProps['items'] = [
    {
      key: 'dashboard',
      label: '📊 Dashboard',
      onClick: () => navigate('/dashboard'),
    },
    {
      key: 'vulnerabilities',
      label: '🔒 Tracked',
      onClick: () => navigate('/vulnerabilities'),
    },
    {
      key: 'explorer',
      label: '🔍 Explorer',
      onClick: () => navigate('/explorer'),
    },
  ];

  const userMenu: MenuProps['items'] = [
    {
      key: 'profile',
      label: username,
      disabled: true,
    },
    {
      type: 'divider',
    },
    {
      key: 'admin',
      label: '👥 User Management',
      onClick: () => navigate('/admin/users'),
    },
    {
      type: 'divider',
    },
    {
      key: 'logout',
      label: 'Logout',
      icon: <LogoutOutlined />,
      onClick: handleLogout,
      danger: true,
    },
  ];

  if (!isAuthenticated) {
    return (
      <LayoutHeader className="bg-gradient-to-r from-slate-900 to-purple-900 shadow-lg border-b border-gray-700 px-6">
        <div className="flex justify-between items-center h-full">
          <div className="text-2xl font-bold text-white">🔐 VulTracker</div>
          <Space>
            <Button type="primary" onClick={() => navigate('/login')}>
              Login
            </Button>
            <Button onClick={() => navigate('/register')}>
              Register
            </Button>
          </Space>
        </div>
      </LayoutHeader>
    );
  }

  return (
    <LayoutHeader className="bg-gradient-to-r from-slate-900 to-purple-900 shadow-lg border-b border-gray-700 px-6">
      <div className="flex justify-between items-center h-full">
        <div
          className="text-2xl font-bold text-white cursor-pointer"
          onClick={() => navigate('/dashboard')}
        >
          🔐 VulTracker
        </div>

        <div className="hidden md:flex">
          <Menu
            mode="horizontal"
            items={menuItems}
            className="border-0 bg-transparent"
            style={{
              color: 'white',
              backgroundColor: 'transparent',
            }}
          />
        </div>

        <Dropdown menu={{ items: userMenu }} trigger={['click']}>
          <Button
            type="text"
            icon={<UserOutlined />}
            className="text-white hover:text-blue-300"
          >
            {username}
          </Button>
        </Dropdown>
      </div>
    </LayoutHeader>
  );
};

