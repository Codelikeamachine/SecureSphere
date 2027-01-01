import React, { useEffect, useState } from 'react';
import { Alert, Button, Card, Empty, Input, Select, Table, Tag, Typography, message } from 'antd';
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

interface Product {
  id: number;
  name: string;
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
  const [products, setProducts] = useState<Product[]>([]);
  const [assignments, setAssignments] = useState<Record<number, number[]>>({});
  const [newMemberEmail, setNewMemberEmail] = useState('');
  const [newMemberRole, setNewMemberRole] = useState('DEVELOPER');
  const [addingMember, setAddingMember] = useState(false);
  const [loading, setLoading] = useState(true);
  const activeOrganization = organizations.find(o => o.id === organizationId);
  const canEditRoles = ['OWNER', 'ADMIN'].includes(activeOrganization?.role ?? '');
  const canManageProducts = ['OWNER', 'ADMIN', 'SECURITY_ADMIN', 'SECURITY'].includes(activeOrganization?.role ?? '');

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

  useEffect(() => {
    if (organizationId === undefined || !canManageProducts) {
      setProducts([]);
      setAssignments({});
      return;
    }
    let active = true;
    apiClient.get<Product[]>('/api/v1/products', { params: { organizationId } })
      .then(async ({ data }) => {
        const rows = await Promise.all(data.map(async product => {
          const response = await apiClient.get<number[]>(`/api/v1/products/${product.id}/members`);
          return [product.id, response.data] as const;
        }));
        if (active) {
          setProducts(data);
          setAssignments(Object.fromEntries(rows));
        }
      })
      .catch(() => { if (active) message.error('Could not load product assignments.'); });
    return () => { active = false; };
  }, [organizationId, canManageProducts]);

  const addMember = async () => {
    if (organizationId === undefined || !newMemberEmail.trim()) return;
    setAddingMember(true);
    try {
      const { data } = await apiClient.post<Member>(`/api/v1/organizations/${organizationId}/members`, {
        email: newMemberEmail.trim(), role: newMemberRole,
      });
      setMembers(items => [...items, data]);
      setNewMemberEmail('');
      message.success('Registered user added to the organization.');
    } catch (error: any) {
      message.error(error.response?.data?.message ?? 'Could not add this member.');
    } finally {
      setAddingMember(false);
    }
  };

  const updateProductAssignments = async (product: Product, nextUserIds: number[]) => {
    const current = assignments[product.id] ?? [];
    const added = nextUserIds.filter(id => !current.includes(id));
    const removed = current.filter(id => !nextUserIds.includes(id));
    try {
      for (const userId of added) {
        await apiClient.post(`/api/v1/products/${product.id}/members`, { userId });
      }
      for (const userId of removed) {
        await apiClient.delete(`/api/v1/products/${product.id}/members/${userId}`);
      }
      setAssignments(value => ({ ...value, [product.id]: nextUserIds }));
      message.success('Product assignments updated.');
    } catch (error: any) {
      message.error(error.response?.data?.message ?? 'Could not update product assignments.');
    }
  };

  const updateRole = async (member: Member, role: string) => {
    try {
      await apiClient.patch(`/api/v1/organizations/${organizationId}/members/${member.userId}/role`, { role });
      setMembers(items => items.map(item => item.userId === member.userId ? { ...item, role } : item));
      message.success('Member role updated.');
    } catch (error: any) {
      message.error(error.response?.data?.message ?? 'Could not update the member role.');
    }
  };

  const columns = [
    { title: 'Name', dataIndex: 'username', key: 'username' },
    { title: 'Email', dataIndex: 'email', key: 'email' },
    {
      title: 'Organization role',
      dataIndex: 'role',
      key: 'role',
      render: (role: string, member: Member) => canEditRoles
        ? <Select size="small" value={role} className="min-w-40" options={
            (activeOrganization?.role === 'OWNER'
              ? ['OWNER', 'ADMIN', 'SECURITY_ADMIN', 'SECURITY', 'DEVELOPER', 'VIEWER']
              : ['SECURITY', 'DEVELOPER', 'VIEWER'])
              .map(value => ({ value, label: value.replace(/_/g, ' ') }))
          } onChange={value => void updateRole(member, value)} />
        : <Tag color={roleColors[role] ?? 'default'}>{role.replace(/_/g, ' ')}</Tag>,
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
          message="Organization role controls"
            description="Owners can manage all roles. Admins can add developers, security members, and viewers. Add a registered account by email, then assign members to products below."
        />

        {canEditRoles && (
          <Card className="!mb-6 !rounded-2xl !border-slate-200 !shadow-sm">
            <div className="mb-3 text-base font-semibold text-slate-900">Add an existing account</div>
            <div className="flex flex-wrap gap-3">
              <Input aria-label="Member email" type="email" value={newMemberEmail}
                onChange={event => setNewMemberEmail(event.target.value)} placeholder="member@company.com"
                className="min-w-64 flex-1" />
              <Select value={newMemberRole} onChange={setNewMemberRole} className="min-w-44"
                options={(activeOrganization?.role === 'OWNER'
                  ? ['OWNER', 'ADMIN', 'SECURITY_ADMIN', 'SECURITY', 'DEVELOPER', 'VIEWER']
                  : ['SECURITY', 'DEVELOPER', 'VIEWER'])
                  .map(role => ({ value: role, label: role.replace(/_/g, ' ') }))} />
              <Button type="primary" loading={addingMember} onClick={() => void addMember()}>Add member</Button>
            </div>
          </Card>
        )}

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

        {canManageProducts && (
          <Card className="!mt-6 !rounded-2xl !border-slate-200 !shadow-sm">
            <div className="mb-4">
              <Title level={4} className="!mb-1 !text-slate-900">Product access</Title>
              <Text className="!text-slate-500">Choose which organization members can access each product.</Text>
            </div>
            <Table<Product> rowKey="id" dataSource={products} pagination={false}
              locale={{ emptyText: <Empty description="No products to assign yet." /> }}
              columns={[
                { title: 'Product', dataIndex: 'name', key: 'name' },
                { title: 'Assigned members', key: 'members', render: (_, product) => (
                  <Select mode="multiple" className="min-w-80 w-full"
                    value={assignments[product.id] ?? []}
                    options={members.map(member => ({ value: member.userId, label: `${member.username} (${member.role})` }))}
                    onChange={values => void updateProductAssignments(product, values)} />
                ) },
              ]} />
          </Card>
        )}
      </div>
    </div>
  );
};
