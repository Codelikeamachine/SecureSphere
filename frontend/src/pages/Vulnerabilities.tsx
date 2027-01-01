import React, { useEffect, useMemo, useState } from 'react';
import { Alert, Card, Empty, Select, Skeleton, Table, Tag, Typography, message } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import apiClient from '../services/apiClient';
import { useSession } from '../hooks/useSession';

const { Paragraph, Text, Title } = Typography;
interface Organization { id: number; name: string; role: string }
interface Member { userId: number; username: string; role: string }
interface Finding {
  id: number; organizationId: number; productId: number; productName: string; ecosystem: string;
  packageName: string; installedVersion: string; cveId: string; description: string; severity: string;
  cvssScore?: number; fixedVersion?: string; status: string; assignedUserId?: number;
  assignedUsername?: string; firstDetectedAt: string; remediationDeadline?: string; detected: boolean;
}
const rolesThatManage = ['OWNER', 'ADMIN', 'SECURITY_ADMIN', 'SECURITY'];
const statusOptions = ['OPEN', 'TRIAGED', 'ASSIGNED', 'IN_PROGRESS', 'PENDING_VERIFICATION', 'RESOLVED', 'CLOSED', 'REOPENED', 'RISK_ACCEPTED'];

export const Vulnerabilities: React.FC = () => {
  const { username } = useSession();
  const [organizations, setOrganizations] = useState<Organization[]>([]);
  const [organizationId, setOrganizationId] = useState<number>();
  const [findings, setFindings] = useState<Finding[]>([]);
  const [members, setMembers] = useState<Member[]>([]);
  const [loading, setLoading] = useState(true);
  const currentOrg = useMemo(() => organizations.find(o => o.id === organizationId), [organizations, organizationId]);
  const canManage = rolesThatManage.includes(currentOrg?.role ?? '');

  useEffect(() => {
    apiClient.get<Organization[]>('/api/v1/organizations').then(({ data }) => {
      setOrganizations(data);
      if (data.length) setOrganizationId(data[0].id);
      else setLoading(false);
    }).catch(() => { message.error('Could not load organizations.'); setLoading(false); });
  }, []);

  useEffect(() => {
    if (organizationId === undefined) return;
    setLoading(true);
    Promise.all([
      apiClient.get<Finding[]>('/api/v1/vulnerabilities', { params: { organizationId } }),
      canManage ? apiClient.get<Member[]>(`/api/v1/organizations/${organizationId}/members`) : Promise.resolve({ data: [] as Member[] }),
    ]).then(([findingResponse, memberResponse]) => {
      setFindings(findingResponse.data); setMembers(memberResponse.data);
    }).catch(() => message.error('Could not load findings for this organization.'))
      .finally(() => setLoading(false));
  }, [organizationId, canManage]);

  const updateStatus = async (finding: Finding, status: string) => {
    try {
      await apiClient.patch(`/api/v1/vulnerabilities/${finding.id}/status`, { status }, { params: { organizationId } });
      setFindings(items => items.map(item => item.id === finding.id ? { ...item, status } : item));
      message.success('Finding status updated.');
    } catch (error: any) { message.error(error.response?.data?.message ?? 'Could not update finding status.'); }
  };

  const assign = async (finding: Finding, userId: number) => {
    try {
      const response = await apiClient.post<Finding>(`/api/v1/vulnerabilities/${finding.id}/assign`, { userId }, { params: { organizationId } });
      setFindings(items => items.map(item => item.id === finding.id ? response.data : item));
      message.success('Finding assigned.');
    } catch (error: any) { message.error(error.response?.data?.message ?? 'Could not assign finding.'); }
  };

  const columns: ColumnsType<Finding> = [
    { title: 'Severity', dataIndex: 'severity', key: 'severity', render: (value: string, row) => <Tag color={value === 'CRITICAL' ? 'red' : value === 'HIGH' ? 'volcano' : value === 'MEDIUM' ? 'gold' : 'blue'}>{value}{row.cvssScore ? ` · ${row.cvssScore}` : ''}</Tag> },
    { title: 'Advisory', dataIndex: 'cveId', key: 'cveId', render: (id: string, row) => <div><Text strong>{id}</Text><div className="max-w-sm truncate text-xs text-slate-500">{row.description}</div></div> },
    { title: 'Product', dataIndex: 'productName', key: 'productName' },
    { title: 'Affected component', key: 'component', render: (_, row) => <div><Text>{row.packageName}</Text><div className="text-xs text-slate-500">{row.ecosystem} · {row.installedVersion}{row.fixedVersion ? ` → ${row.fixedVersion}` : ''}</div></div> },
    { title: 'Status', dataIndex: 'status', key: 'status', render: (status: string, row) => <Select size="small" value={status} options={statusOptions.map(value => ({ value, label: value.replace(/_/g, ' ') }))} onChange={value => void updateStatus(row, value)} disabled={!canManage && row.assignedUsername !== username} className="min-w-40" /> },
    { title: 'Assignee', key: 'assignee', render: (_, row) => canManage
      ? <Select size="small" allowClear value={row.assignedUserId} placeholder="Assign" className="min-w-32" options={members.filter(m => ['DEVELOPER','SECURITY','SECURITY_ADMIN'].includes(m.role)).map(m => ({ value: m.userId, label: m.username }))} onChange={value => value && void assign(row, value)} />
      : row.assignedUsername ?? 'Unassigned' },
    { title: 'Detection', key: 'detected', render: (_, row) => row.detected ? <Tag color="red">Detected</Tag> : <Tag color="green">Not detected</Tag> },
  ];

  return <div className="min-h-full bg-slate-50 px-8 py-9 max-sm:px-4"><div className="mx-auto max-w-7xl">
    <div className="mb-7 flex flex-wrap items-end justify-between gap-4"><div>
      <Text className="text-sm font-semibold uppercase tracking-[0.14em] !text-indigo-600">Risk management</Text>
      <Title level={2} className="!mb-2 !mt-2 !text-slate-900">Vulnerability findings</Title>
      <Paragraph className="!mb-0 max-w-2xl !text-slate-500">Findings are created from version-specific OSV matches and persist through follow-up scans.</Paragraph>
    </div>{organizations.length > 1 && <Select value={organizationId} onChange={setOrganizationId} className="min-w-56" options={organizations.map(o => ({ value: o.id, label: o.name }))} />}</div>
    <Alert className="!mb-5" type="info" showIcon message="Advisory coverage" description="OSV coverage depends on the package ecosystem and the advisory records available to the service. Review affected ranges and confirm remediation through a new scan." />
    <Card className="!rounded-2xl !border-slate-200 !shadow-sm">{loading ? <Skeleton active /> : <Table rowKey="id" dataSource={findings} columns={columns} scroll={{ x: 1100 }} pagination={{ pageSize: 20, showSizeChanger: true }} locale={{ emptyText: <Empty description="No findings recorded for this organization yet. Run a dependency scan to check its products." /> }} />}</Card>
  </div></div>;
};
