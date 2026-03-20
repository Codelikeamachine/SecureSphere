import React from 'react';
import { Layout, Button, Dropdown, Space, Menu, message } from 'antd';
import { LogoutOutlined, UserOutlined, MenuOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import { useSession, clearSession } from '../hooks/useSession';
import apiClient from '../services/apiClient';
import type { MenuProps } from 'antd';

const { Header: AntHeader } = Layout;

export const Header: React.FC = () => {
  const navigate = useNavigate();
  const { username, token } = useSession();

  const handleLogout = async () => {
    try {
      if (token) {
        await apiClient.post('/api/auth/logout');
      }
    } catch (error) {
      console.error('Logout error:', error);
    } finally {
      clearSession();
      navigate('/login');
    }
  };

  const userMenuItems: MenuProps['items'] = [
    {
      key: 'profile',
      label: `User: ${username}`,
      disabled: true,
    },
    { type: 'divider' },
    {
      key: 'logout',
      label: 'Logout',
      icon: <LogoutOutlined />,
      onClick: handleLogout,
      danger: true,
    },
  ];

  if (!token) {
    return (
      <AntHeader className="bg-white shadow-sm flex items-center justify-between px-6">
        <h1 className="text-2xl font-bold text-blue-600 m-0">🔐 VulTracker</h1>
        <Space>
          <Button type="primary" onClick={() => navigate('/login')}>
            Login
          </Button>
          <Button onClick={() => navigate('/register')}>
            Register
          </Button>
        </Space>
      </AntHeader>
    );
  }

  return (
    <AntHeader className="bg-white shadow-md flex items-center justify-between px-6">
      <h1 className="text-2xl font-bold text-blue-600 m-0 cursor-pointer" onClick={() => navigate('/dashboard')}>
        🔐 VulTracker
      </h1>

      <Dropdown menu={{ items: userMenuItems }} trigger={['click']}>
        <Button type="text" icon={<UserOutlined />}>
          {username}
        </Button>
      </Dropdown>
    </AntHeader>
  );
};

