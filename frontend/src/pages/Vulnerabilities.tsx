import React, { useEffect, useState } from 'react';
import {
  Card,
  Row,
  Col,
  Button,
  Space,
  Tag,
  Empty,
  message,
  Popconfirm,
  Select,
  Input,
  Segmented,
  Statistic,
  Modal,
  Form,
} from 'antd';
import {
  DeleteOutlined,
  CheckOutlined,
  CloseOutlined,
  DownloadOutlined,
  FilterOutlined,
} from '@ant-design/icons';
import apiClient from '../services/apiClient';

interface UserVulnerability {
  id: number;
  projectId?: number;
  projectName?: string;
  dependencyId: number;
  dependencyKey: string;
  dependencyVersion: string;
  cveId: string;
  description: string;
  severity: string;
  cvssScore: number;
  status: string;
  affectedVersionRange: string;
  safeVersion: string;
  notes?: string;
  detectedAt: string;
  fixedAt?: string;
}

interface DashboardSummary {
  openCount: number;
  fixedCount: number;
  nonFixableCount: number;
  totalTracked: number;
  projectRiskScore: number;
  severityBreakdown: Record<string, number>;
  recentVulnerabilities: UserVulnerability[];
  recentScans: any[];
}

export const Vulnerabilities: React.FC = () => {
  const [vulnerabilities, setVulnerabilities] = useState<UserVulnerability[]>([]);
  const [dashboard, setDashboard] = useState<DashboardSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState<string>('OPEN');
  const [keyword, setKeyword] = useState<string>('');
  const [selectedVuln, setSelectedVuln] = useState<UserVulnerability | null>(null);
  const [updateModalVisible, setUpdateModalVisible] = useState(false);
  const [updateForm] = Form.useForm();
  const [updating, setUpdating] = useState(false);

  useEffect(() => {
    loadDashboard();
    loadVulnerabilities();
  }, [statusFilter, keyword]);

  const loadDashboard = async () => {
    try {
      const response = await apiClient.get('/api/vulnerabilities/dashboard');
      setDashboard(response.data);
    } catch (error: any) {
      message.error('Failed to load dashboard');
    }
  };

  const loadVulnerabilities = async () => {
    setLoading(true);
    try {
      const response = await apiClient.get('/api/vulnerabilities', {
        params: {
          status: statusFilter === 'ALL' ? null : statusFilter,
          keyword: keyword || null,
        },
      });
      setVulnerabilities(response.data);
    } catch (error: any) {
      message.error('Failed to load vulnerabilities');
    } finally {
      setLoading(false);
    }
  };

  const handleDelete = async (id: number) => {
    try {
      await apiClient.delete(`/api/vulnerabilities/${id}`);
      message.success('Vulnerability removed');
      loadVulnerabilities();
      loadDashboard();
    } catch (error: any) {
      message.error('Failed to delete vulnerability');
    }
  };

  const handleStatusUpdate = async (id: number, newStatus: string) => {
    setSelectedVuln(vulnerabilities.find((v) => v.id === id) || null);
    updateForm.setFieldsValue({ status: newStatus, notes: '' });
    setUpdateModalVisible(true);
  };

  const submitStatusUpdate = async () => {
    if (!selectedVuln) return;
    
    const values = await updateForm.validateFields();
    setUpdating(true);
    try {
      await apiClient.put(`/api/vulnerabilities/${selectedVuln.id}/status`, {
        status: values.status,
        notes: values.notes || '',
      });
      message.success('Status updated successfully');
      setUpdateModalVisible(false);
      loadVulnerabilities();
      loadDashboard();
    } catch (error: any) {
      message.error('Failed to update status');
    } finally {
      setUpdating(false);
    }
  };

  const handleExport = async () => {
    try {
      const response = await apiClient.get('/api/vulnerabilities/export', {
        params: { status: statusFilter === 'ALL' ? null : statusFilter },
      });
      const blob = new Blob([response.data], { type: 'text/csv' });
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `vulnerabilities-${new Date().toISOString().split('T')[0]}.csv`;
      link.click();
      message.success('Export successful');
    } catch (error: any) {
      message.error('Export failed');
    }
  };

  const severityColor: Record<string, string> = {
    CRITICAL: 'red',
    HIGH: 'orange',
    MEDIUM: 'gold',
    LOW: 'cyan',
  };

  const statusColor: Record<string, string> = {
    OPEN: 'red',
    FIXED: 'green',
    NON_FIXABLE: 'purple',
  };

  return (
    <div className="p-6 min-h-screen bg-stone-900">
      <div className="max-w-7xl mx-auto">
        {/* Header */}
        <Row gutter={[24, 24]} className="mb-8">
          <Col xs={24}>
            <Card className="shadow-lg border-0 bg-gradient-to-r from-purple-900 to-indigo-900">
              <h1 className="text-3xl font-bold text-white mb-2">🔒 Tracked Vulnerabilities</h1>
              <p className="text-gray-300">Manage and track security vulnerabilities across your projects</p>
            </Card>
          </Col>
        </Row>

        {/* Summary Stats */}
        {dashboard && (
          <Row gutter={[24, 24]} className="mb-8">
            <Col xs={24} sm={12} md={6}>
              <Card className="shadow-lg border-0 bg-stone-800">
                <Statistic
                  title={<span className="text-gray-400">Total Tracked</span>}
                  value={dashboard.totalTracked}
                  valueStyle={{ color: '#1890ff' }}
                />
              </Card>
            </Col>
            <Col xs={24} sm={12} md={6}>
              <Card className="shadow-lg border-0 bg-stone-800">
                <Statistic
                  title={<span className="text-gray-400">Open</span>}
                  value={dashboard.openCount}
                  valueStyle={{ color: '#ff4d4f' }}
                />
              </Card>
            </Col>
            <Col xs={24} sm={12} md={6}>
              <Card className="shadow-lg border-0 bg-stone-800">
                <Statistic
                  title={<span className="text-gray-400">Fixed</span>}
                  value={dashboard.fixedCount}
                  valueStyle={{ color: '#52c41a' }}
                />
              </Card>
            </Col>
            <Col xs={24} sm={12} md={6}>
              <Card className="shadow-lg border-0 bg-stone-800">
                <Statistic
                  title={<span className="text-gray-400">Risk Score</span>}
                  value={(dashboard.projectRiskScore * 100).toFixed(1)}
                  suffix="%"
                  valueStyle={{ color: dashboard.projectRiskScore > 0.7 ? '#ff4d4f' : '#1890ff' }}
                />
              </Card>
            </Col>
          </Row>
        )}

        {/* Filters */}
        <Row gutter={[24, 24]} className="mb-8">
          <Col xs={24}>
            <Card className="shadow-lg border-0 bg-stone-800">
              <Row gutter={[16, 16]} align="middle">
                <Col xs={24} sm={12} md={6}>
                  <label className="block text-sm font-semibold text-gray-300 mb-2">Status</label>
                  <Segmented
                    options={[
                      { label: '🔴 Open', value: 'OPEN' },
                      { label: '🟢 Fixed', value: 'FIXED' },
                      { label: '🟣 Non-Fixable', value: 'NON_FIXABLE' },
                      { label: 'All', value: 'ALL' },
                    ]}
                    value={statusFilter}
                    onChange={(value) => setStatusFilter(value as string)}
                  />
                </Col>
                <Col xs={24} sm={12} md={18}>
                  <label className="block text-sm font-semibold text-gray-300 mb-2">Search</label>
                  <Input
                    placeholder="Search by CVE ID or dependency..."
                    value={keyword}
                    onChange={(e) => setKeyword(e.target.value)}
                    prefix={<FilterOutlined />}
                  />
                </Col>
              </Row>
              <Row gutter={[16, 16]} className="mt-4">
                <Col xs={24}>
                  <Space>
                    <Button type="primary" onClick={loadVulnerabilities} loading={loading}>
                      Search
                    </Button>
                    <Button icon={<DownloadOutlined />} onClick={handleExport}>
                      Export CSV
                    </Button>
                  </Space>
                </Col>
              </Row>
            </Card>
          </Col>
        </Row>

        {/* Vulnerabilities Grid */}
        {loading ? (
          <div className="text-center py-12">
            <p className="text-gray-400">Loading...</p>
          </div>
        ) : vulnerabilities.length === 0 ? (
          <Empty description="No vulnerabilities found" />
        ) : (
          <Row gutter={[24, 24]}>
            {vulnerabilities.map((vuln) => (
              <Col key={vuln.id} xs={24} sm={12} md={8} lg={6}>
                <Card
                  className="shadow-lg border-0 h-full hover:shadow-2xl transition-shadow"
                  hoverable
                  style={{
                    backgroundColor: '#1f2937',
                    borderLeft: `4px solid ${
                      vuln.severity === 'CRITICAL'
                        ? '#ff4d4f'
                        : vuln.severity === 'HIGH'
                        ? '#ff7a45'
                        : vuln.severity === 'MEDIUM'
                        ? '#faad14'
                        : '#1890ff'
                    }`,
                  }}
                >
                  <div className="mb-3">
                    <div className="flex justify-between items-start mb-2">
                      <span className="text-sm font-bold text-gray-400">CVE</span>
                      <Tag color={severityColor[vuln.severity]} className="text-xs font-bold">
                        {vuln.severity}
                      </Tag>
                    </div>
                    <p className="font-bold text-white break-words">{vuln.cveId}</p>
                  </div>

                  <div className="mb-3">
                    <p className="text-xs text-gray-400 mb-1">Dependency</p>
                    <p className="text-sm font-mono text-gray-200 break-words">
                      {vuln.dependencyKey}:{vuln.dependencyVersion}
                    </p>
                  </div>

                  {vuln.safeVersion && (
                    <div className="mb-3 p-2 bg-green-900 rounded">
                      <p className="text-xs text-green-300">
                        ✅ Safe Version: <span className="font-bold">{vuln.safeVersion}</span>
                      </p>
                    </div>
                  )}

                  <div className="mb-3">
                    <p className="text-xs text-gray-400">CVSS Score</p>
                    <div className="flex items-center">
                      <div className="flex-1 bg-gray-700 rounded h-2">
                        <div
                          className={`h-2 rounded ${
                            vuln.cvssScore >= 9
                              ? 'bg-red-600'
                              : vuln.cvssScore >= 7
                              ? 'bg-orange-600'
                              : vuln.cvssScore >= 4
                              ? 'bg-yellow-600'
                              : 'bg-blue-600'
                          }`}
                          style={{ width: `${(vuln.cvssScore / 10) * 100}%` }}
                        ></div>
                      </div>
                      <span className="ml-2 font-bold text-white text-sm">{vuln.cvssScore?.toFixed(1)}</span>
                    </div>
                  </div>

                  <div className="mb-3">
                    <Tag
                      color={statusColor[vuln.status]}
                      className="w-full text-center"
                    >
                      {vuln.status}
                    </Tag>
                  </div>

                  <Space direction="vertical" style={{ width: '100%' }} size="small">
                    {vuln.status === 'OPEN' && (
                      <>
                        <Button
                          type="primary"
                          size="small"
                          icon={<CheckOutlined />}
                          block
                          onClick={() => handleStatusUpdate(vuln.id, 'FIXED')}
                        >
                          Mark Fixed
                        </Button>
                        <Button
                          size="small"
                          icon={<CloseOutlined />}
                          block
                          onClick={() => handleStatusUpdate(vuln.id, 'NON_FIXABLE')}
                        >
                          Non-Fixable
                        </Button>
                      </>
                    )}
                    <Popconfirm
                      title="Delete"
                      description="Remove this tracked vulnerability?"
                      onConfirm={() => handleDelete(vuln.id)}
                      okText="Yes"
                      cancelText="No"
                    >
                      <Button danger size="small" block icon={<DeleteOutlined />}>
                        Delete
                      </Button>
                    </Popconfirm>
                  </Space>
                </Card>
              </Col>
            ))}
          </Row>
        )}
      </div>

      {/* Status Update Modal */}
      <Modal
        title="Update Status"
        open={updateModalVisible}
        onOk={submitStatusUpdate}
        onCancel={() => setUpdateModalVisible(false)}
        confirmLoading={updating}
      >
        <Form form={updateForm} layout="vertical">
          <Form.Item
            name="status"
            label="New Status"
            rules={[{ required: true }]}
          >
            <Select
              options={[
                { label: 'Open', value: 'OPEN' },
                { label: 'Fixed', value: 'FIXED' },
                { label: 'Non-Fixable', value: 'NON_FIXABLE' },
              ]}
            />
          </Form.Item>
          <Form.Item name="notes" label="Notes">
            <Input.TextArea
              placeholder="Add any notes about this change..."
              rows={3}
            />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};

