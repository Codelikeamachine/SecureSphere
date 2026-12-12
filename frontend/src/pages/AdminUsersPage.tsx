import React, { useEffect, useState } from 'react';
import { Alert, Card, Empty, Select, Table, Tag, Typography, message } from 'antd';
import apiClient from '../services/apiClient';

const { Text, Title } = Typography;

interface Organization {
  id: number;
  name: string;
  role: string;
}

interface Member {
  userId: number;
  username: string;
  email: string;
  role: string;
}

const roleColors: Record<string, string> = {
  OWNER: 'purple',
  ADMIN: 'blue',
  SECURITY_ADMIN: 'volcano',
  SECURITY: 'orange',
  DEVELOPER: 'cyan',
  VIEWER: 'default',
};

export const AdminUsersPage: React.FC = () => {
  const [organizations, setOrganizations] = useState<Organization[]>([]);
  const [organizationId, setOrganizationId] = useState<number>();
  const [members, setMembers] = useState<Member[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const loadOrganizations = async () => {
      try {
        const response = await apiClient.get<Organization[]>('/api/v1/organizations');
        setOrganizations(response.data);
        setOrganizationId(response.data[0]?.id);
        if (response.data.length === 0) setLoading(false);
      } catch {
        message.error('Could not load organization memberships.');
        setLoading(false);
      }
    };
    void loadOrganizations();
  }, []);

  useEffect(() => {
    if (organizationId === undefined) {
      setMembers([]);
      return;
    }
    const loadMembers = async () => {
      setLoading(true);
      setMembers([]);
      try {
        const response = await apiClient.get<Member[]>(
          `/api/v1/organizations/${organizationId}/members`,
        );
        setMembers(response.data);
      } catch {
        setMembers([]);
        message.error('Could not load members. Your organization role may not have permission.');
      } finally {
        setLoading(false);
      }
    };
    void loadMembers();
  }, [organizationId]);

  const columns = [
    { title: 'Name', dataIndex: 'username', key: 'username' },
    { title: 'Email', dataIndex: 'email', key: 'email' },
    {
      title: 'Organization role',
      dataIndex: 'role',
      key: 'role',
      render: (role: string) => (
        <Tag color={roleColors[role] ?? 'default'}>{role.replace('_', ' ')}</Tag>
      ),
    },
  ];

  return (
    <div className="min-h-full bg-slate-50 px-8 py-9 max-sm:px-4">
      <div className="mx-auto max-w-7xl">
        <div className="mb-8 flex flex-wrap items-end justify-between gap-4">
          <div>
            <Text className="text-sm font-semibold uppercase tracking-[0.14em] !text-indigo-600">
              Organization
            </Text>
            <Title level={2} className="!mb-2 !mt-2 !text-slate-900">Team members</Title>
            <Text className="!text-slate-500">Review members and their organization roles.</Text>
          </div>
          {organizations.length > 1 && (
            <Select
              aria-label="Organization"
              value={organizationId}
              onChange={setOrganizationId}
              className="min-w-56"
              options={organizations.map(({ id, name }) => ({ value: id, label: name }))}
            />
          )}
        </div>

        <Alert
          className="!mb-6"
          type="info"
          showIcon
          message="Read-only member directory"
          description="Invitations, role changes, and member removal are not yet available in the organization API."
        />

        <Card className="!rounded-2xl !border-slate-200 !shadow-sm">
          <div className="mb-4">
            <Title level={4} className="!mb-1 !text-slate-900">Organization members</Title>
            <Text className="!text-slate-500">
              {members.length} {members.length === 1 ? 'member' : 'members'}
            </Text>
          </div>
          <Table
            rowKey="userId"
            columns={columns}
            dataSource={members}
            loading={loading}
            pagination={{ pageSize: 10, showSizeChanger: true }}
            locale={{
              emptyText: (
                <Empty description={organizationId === undefined
                  ? 'No organization membership found.'
                  : 'No members to display or access is restricted.'} />
              ),
            }}
          />
        </Card>
      </div>
    </div>
  );
};
