import React, { useEffect, useState } from 'react';
import {
  Card,
  Row,
  Col,
  Table,
  Button,
  Space,
  Modal,
  Select,
  message,
  Popconfirm,
  Tag,
  Empty,
  Spin,
} from 'antd';
import { DeleteOutlined, EditOutlined, UserOutlined } from '@ant-design/icons';
import apiClient from '../services/apiClient';

interface User {
  id: number;
  username: string;
  email: string;
  role: string;
  status: string;
  createdAt: string;
}

export const AdminUsersPage: React.FC = () => {
  const [users, setUsers] = useState<User[]>([]);
  const [loading, setLoading] = useState(true);
  const [selectedUser, setSelectedUser] = useState<User | null>(null);
  const [modalVisible, setModalVisible] = useState(false);
  const [newRole, setNewRole] = useState<string>('');
  const [updating, setUpdating] = useState(false);

  useEffect(() => {
    loadUsers();
  }, []);

  const loadUsers = async () => {
    setLoading(true);
    try {
      const response = await apiClient.get('/api/admin/users');
      setUsers(response.data);
    } catch (error: any) {
      message.error('Failed to load users');
    } finally {
      setLoading(false);
    }
  };

  const handleEditRole = (user: User) => {
    setSelectedUser(user);
    setNewRole(user.role);
    setModalVisible(true);
  };

  const handleUpdateRole = async () => {
    if (!selectedUser || !newRole) return;

    setUpdating(true);
    try {
      await apiClient.put(`/api/admin/users/${selectedUser.id}/role`, {
        role: newRole,
      });
      message.success('User role updated successfully');
      setModalVisible(false);
      loadUsers();
    } catch (error: any) {
      message.error('Failed to update user role');
    } finally {
      setUpdating(false);
    }
  };

  const handleDeleteUser = async (userId: number) => {
    try {
      await apiClient.delete(`/api/admin/users/${userId}`);
      message.success('User deleted successfully');
      loadUsers();
    } catch (error: any) {
      message.error('Failed to delete user');
    }
  };

  const columns = [
    {
      title: 'Username',
      dataIndex: 'username',
      key: 'username',
      render: (text: string) => (
        <div className="flex items-center gap-2">
          <UserOutlined />
          <span>{text}</span>
        </div>
      ),
    },
    {
      title: 'Email',
      dataIndex: 'email',
      key: 'email',
    },
    {
      title: 'Role',
      dataIndex: 'role',
      key: 'role',
      render: (text: string) => {
        const colors: Record<string, string> = {
          ADMIN: 'red',
          SECURITY: 'orange',
          DEVELOPER: 'blue',
          VIEWER: 'cyan',
        };
        return <Tag color={colors[text] || 'default'}>{text}</Tag>;
      },
    },
    {
      title: 'Status',
      dataIndex: 'status',
      key: 'status',
      render: (text: string) => (
        <Tag color={text === 'ACTIVE' ? 'green' : 'red'}>{text}</Tag>
      ),
    },
    {
      title: 'Created',
      dataIndex: 'createdAt',
      key: 'createdAt',
      render: (text: string) => new Date(text).toLocaleDateString(),
    },
    {
      title: 'Actions',
      key: 'actions',
      render: (_: any, record: User) => (
        <Space>
          <Button
            type="primary"
            size="small"
            icon={<EditOutlined />}
            onClick={() => handleEditRole(record)}
          >
            Edit Role
          </Button>
          <Popconfirm
            title="Delete User"
            description="Are you sure you want to delete this user?"
            onConfirm={() => handleDeleteUser(record.id)}
            okText="Yes"
            cancelText="No"
          >
            <Button danger size="small" icon={<DeleteOutlined />}>
              Delete
            </Button>
          </Popconfirm>
        </Space>
      ),
    },
  ];

  return (
    <div className="p-6 min-h-screen bg-stone-900">
      <div className="max-w-7xl mx-auto">
        <Row gutter={[24, 24]} className="mb-8">
          <Col xs={24}>
            <Card className="shadow-lg border-0 bg-gradient-to-r from-purple-900 to-indigo-900">
              <h1 className="text-3xl font-bold text-white mb-2">👥 User Management</h1>
              <p className="text-gray-300">Manage users and assign roles</p>
            </Card>
          </Col>
        </Row>

        <Row gutter={[24, 24]}>
          <Col xs={24}>
            <Card className="shadow-lg border-0 bg-stone-800">
              {loading ? (
                <Spin />
              ) : users.length === 0 ? (
                <Empty description="No users found" />
              ) : (
                <Table
                  columns={columns}
                  dataSource={users}
                  rowKey="id"
                  pagination={{ pageSize: 10 }}
                  scroll={{ x: 1000 }}
                />
              )}
            </Card>
          </Col>
        </Row>
      </div>

      <Modal
        title="Edit User Role"
        open={modalVisible}
        onOk={handleUpdateRole}
        onCancel={() => setModalVisible(false)}
        confirmLoading={updating}
      >
        {selectedUser && (
          <div>
            <p className="mb-4">
              <strong>User:</strong> {selectedUser.username}
            </p>
            <p className="mb-4">
              <label>Select New Role:</label>
              <Select
                value={newRole}
                onChange={setNewRole}
                style={{ width: '100%', marginTop: '8px' }}
                options={[
                  { label: 'Admin', value: 'ADMIN' },
                  { label: 'Security', value: 'SECURITY' },
                  { label: 'Developer', value: 'DEVELOPER' },
                  { label: 'Viewer', value: 'VIEWER' },
                ]}
              />
            </p>
          </div>
        )}
      </Modal>
    </div>
  );
};

