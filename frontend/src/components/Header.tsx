import React, { useEffect, useState } from 'react';
import { Layout, Menu, Button, Dropdown, Space, Typography, Drawer, message } from 'antd';
import {
  AppstoreOutlined,
  BugOutlined,
  FileSearchOutlined,
  LogoutOutlined,
  MenuOutlined,
  SearchOutlined,
  TeamOutlined,
  UserOutlined,
} from '@ant-design/icons';
import { useLocation, useNavigate } from 'react-router-dom';
import { useSession, clearSession } from '../hooks/useSession';
import apiClient from '../services/apiClient';
import type { MenuProps } from 'antd';

const { Sider, Header: LayoutHeader, Content } = Layout;
const { Text } = Typography;

interface HeaderProps {
  children: React.ReactNode;
}

interface OrganizationMembership {
  role: string;
}

export const Header: React.FC<HeaderProps> = ({ children }) => {
  const navigate = useNavigate();
  const location = useLocation();
  const { username } = useSession();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [canViewMembers, setCanViewMembers] = useState(false);

  useEffect(() => {
    apiClient.get<OrganizationMembership[]>('/api/v1/organizations')
      .then(({ data }) => {
        setCanViewMembers(data.some(({ role }) =>
          ['OWNER', 'ADMIN', 'SECURITY_ADMIN', 'SECURITY'].includes(role),
        ));
      })
      .catch(() => message.error('Could not load workspace permissions.'));
  }, []);

  const handleNavigation = (path: string) => {
    navigate(path);
    setMobileMenuOpen(false);
  };

  const handleLogout = async () => {
    try {
      await apiClient.post('/api/v1/auth/signout');
    } catch (error: any) {
      console.error('Logout error:', error);
    } finally {
      clearSession();
      navigate('/login');
    }
  };

  const menuItems: MenuProps['items'] = [
    {
      key: '/dashboard',
      icon: <AppstoreOutlined />,
      label: 'Overview & products',
    },
    {
      key: '/vulnerabilities',
      icon: <BugOutlined />,
      label: 'Findings & scan activity',
    },
    {
      key: '/scans',
      icon: <FileSearchOutlined />,
      label: 'Dependency scans',
    },
    ...(canViewMembers ? [{
      key: '/admin/users',
      icon: <TeamOutlined />,
      label: 'Team members',
    }] : []),
    {
      key: '/cve-search',
      icon: <SearchOutlined />,
      label: 'CVE explorer',
    },
  ];

  const userMenu: MenuProps['items'] = [
    {
      key: 'profile',
      label: username ?? 'Account',
      disabled: true,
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

  return (
    <Layout className="min-h-screen bg-slate-50">
      <Sider
        breakpoint="lg"
        collapsedWidth="0"
        width={248}
        className="!fixed !inset-y-0 !left-0 z-20 border-r border-slate-200 bg-white"
      >
        <div className="flex h-20 items-center gap-3 border-b border-slate-100 px-6">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-indigo-600 text-lg font-bold text-white">
            S
          </div>
          <div className="leading-tight">
            <div className="text-base font-semibold text-slate-900">SecureSphere</div>
            <Text className="!text-xs !text-slate-500">Product security</Text>
          </div>
        </div>
        <div className="px-3 pt-7">
          <Text className="px-3 text-xs font-semibold uppercase tracking-wider !text-slate-400">
            Workspace
          </Text>
          <Menu
            mode="inline"
            selectedKeys={[location.pathname]}
            items={menuItems}
            className="!mt-3 !border-0 !bg-white !text-slate-600"
            onClick={({ key }) => handleNavigation(key)}
          />
        </div>
        <div className="absolute bottom-0 w-full border-t border-slate-100 p-4">
          <div className="mb-3 rounded-xl bg-slate-50 p-3">
            <div className="text-xs font-medium text-slate-500">Signed in as</div>
            <div className="mt-1 truncate text-sm font-semibold text-slate-800">{username}</div>
          </div>
          <Dropdown menu={{ items: userMenu }} trigger={['click']} placement="topRight">
            <Button block icon={<UserOutlined />} className="!justify-start">
              Account
            </Button>
          </Dropdown>
        </div>
      </Sider>
      <Drawer
        title={<span className="font-semibold text-slate-900">SecureSphere</span>}
        placement="left"
        width={260}
        open={mobileMenuOpen}
        onClose={() => setMobileMenuOpen(false)}
        className="lg:hidden"
      >
        <Menu
          mode="inline"
          selectedKeys={[location.pathname]}
          items={menuItems}
          className="!border-0"
          onClick={({ key }) => handleNavigation(key)}
        />
      </Drawer>
      <Layout className="min-h-screen !ml-[248px] max-lg:!ml-0">
        <LayoutHeader className="sticky top-0 z-10 flex h-16 items-center justify-end border-b border-slate-200 !bg-white px-8 max-sm:!px-4">
          <Space>
            <Button
              type="text"
              icon={<MenuOutlined />}
              onClick={() => setMobileMenuOpen(true)}
              className="!mr-auto lg:!hidden"
              aria-label="Open navigation"
            />
            <Text className="!text-sm !text-slate-500">Secure workspace</Text>
            <Button
              type="text"
              icon={<LogoutOutlined />}
              onClick={handleLogout}
              className="!text-slate-600"
            >
              Sign out
            </Button>
          </Space>
        </LayoutHeader>
        <Content className="min-h-[calc(100vh-64px)]">{children}</Content>
      </Layout>
    </Layout>
  );
};
