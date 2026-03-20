import React, { useEffect, useState } from 'react';
import {
  Card,
  Row,
  Col,
  Button,
  Upload,
  Modal,
  Table,
  Checkbox,
  Empty,
  message,
  Select,
  Statistic,
} from 'antd';
import { UploadOutlined, PlusOutlined } from '@ant-design/icons';
import type { UploadFile } from 'antd/es/upload/interface';
import apiClient from '../services/apiClient';

interface Dependency {
  dependencyId: number;
  groupId: string;
  artifactId: string;
  version: string;
  hasVulnerability: boolean;
  vulnerabilities: Vulnerability[];
}

interface Vulnerability {
  dependencyId: number;
  vulnerabilityId: number;
  cveId: string;
  description: string;
  severity: string;
  cvssScore: number;
  affectedVersionRange: string;
  safeVersion: string;
}

interface ScanResults {
  totalDependencies: number;
  vulnerableDependencies: number;
  results: Dependency[];
}

interface Project {
  id: number;
  name: string;
}

export const Dashboard: React.FC = () => {
  const [scanResults, setScanResults] = useState<ScanResults | null>(null);
  const [isModalVisible, setIsModalVisible] = useState(false);
  const [selectedVulnerabilities, setSelectedVulnerabilities] = useState<Set<string>>(new Set());
  const [loading, setLoading] = useState(false);
  const [projects, setProjects] = useState<Project[]>([]);
  const [selectedProjectId, setSelectedProjectId] = useState<number | null>(null);

  useEffect(() => {
    loadProjects();
  }, []);

  const loadProjects = async () => {
    try {
      const response = await apiClient.get('/api/projects');
      setProjects(response.data);
    } catch (error: any) {
      message.error('Failed to load projects');
    }
  };

  const handleUpload = async (file: UploadFile) => {
    setLoading(true);
    const formData = new FormData();
    formData.append('file', file as any);
    if (selectedProjectId) {
      formData.append('projectId', selectedProjectId.toString());
    }

    try {
      const response = await apiClient.post('/api/scan', formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      });
      setScanResults(response.data);
      setSelectedVulnerabilities(new Set());
      setIsModalVisible(true);
    } catch (error: any) {
      message.error(error.response?.data?.message || 'Scan failed');
    } finally {
      setLoading(false);
    }
  };

  const handleTrackVulnerabilities = async () => {
    if (selectedVulnerabilities.size === 0) {
      message.warning('Please select at least one vulnerability');
      return;
    }

    const selections = Array.from(selectedVulnerabilities).map((id) => {
      const [depId, vulnId] = id.split('-');
      return {
        dependencyId: parseInt(depId),
        vulnerabilityId: parseInt(vulnId),
      };
    });

    setLoading(true);
    try {
      await apiClient.post('/api/vulnerabilities', {
        projectId: selectedProjectId || null,
        selections,
        notes: 'Tracked from dashboard scan',
      });
      message.success('Vulnerabilities tracked successfully!');
      setIsModalVisible(false);
      setScanResults(null);
      setSelectedVulnerabilities(new Set());
    } catch (error: any) {
      message.error(error.response?.data?.message || 'Failed to track vulnerabilities');
    } finally {
      setLoading(false);
    }
  };

  const toggleVulnerability = (depId: number, vulnId: number) => {
    const key = `${depId}-${vulnId}`;
    const newSelected = new Set(selectedVulnerabilities);
    if (newSelected.has(key)) {
      newSelected.delete(key);
    } else {
      newSelected.add(key);
    }
    setSelectedVulnerabilities(newSelected);
  };

  const vulnerabilityColumns = [
    {
      title: 'CVE ID',
      dataIndex: 'cveId',
      key: 'cveId',
      render: (text: string) => <span className="font-mono font-bold text-red-600">{text}</span>,
    },
    {
      title: 'Severity',
      dataIndex: 'severity',
      key: 'severity',
      render: (text: string) => {
        const colors: Record<string, string> = {
          CRITICAL: 'bg-red-600 text-white',
          HIGH: 'bg-orange-600 text-white',
          MEDIUM: 'bg-yellow-600 text-white',
          LOW: 'bg-blue-600 text-white',
        };
        return <span className={`px-2 py-1 rounded text-xs font-bold ${colors[text] || ''}`}>{text}</span>;
      },
    },
    {
      title: 'CVSS Score',
      dataIndex: 'cvssScore',
      key: 'cvssScore',
      render: (score: number) => <span className="font-bold">{score?.toFixed(1) || 'N/A'}</span>,
    },
    {
      title: 'Safe Version',
      dataIndex: 'safeVersion',
      key: 'safeVersion',
      render: (text: string) => <span className="text-green-600 font-bold">{text || 'N/A'}</span>,
    },
    {
      title: 'Action',
      key: 'action',
      render: (_: any, record: Vulnerability) => (
        <Checkbox
          checked={selectedVulnerabilities.has(`${record.dependencyId}-${record.vulnerabilityId}`)}
          onChange={() => toggleVulnerability(record.dependencyId, record.vulnerabilityId)}
        />
      ),
    },
  ];

  return (
    <div className="p-6 min-h-screen bg-stone-900">
      <div className="max-w-7xl mx-auto">
        <Row gutter={[24, 24]} className="mb-8">
          <Col xs={24}>
            <Card className="shadow-lg border-0 bg-gradient-to-r from-purple-900 to-indigo-900">
              <h1 className="text-3xl font-bold text-white mb-2">📊 Scan Dashboard</h1>
              <p className="text-gray-300">Upload your pom.xml file to scan for vulnerabilities</p>
            </Card>
          </Col>
        </Row>

        <Row gutter={[24, 24]} className="mb-8">
          <Col xs={24} md={12}>
            <Card className="shadow-lg border-0 bg-stone-800">
              <h2 className="text-lg font-bold text-white mb-4">🔍 Scan New Project</h2>
              <div className="mb-4">
                <label className="block text-sm font-semibold text-gray-300 mb-2">
                  Select Project (Optional)
                </label>
                <Select
                  placeholder="Choose a project"
                  onChange={(value) => setSelectedProjectId(value)}
                  value={selectedProjectId}
                  options={[
                    { label: 'No Project', value: null },
                    ...projects.map((p) => ({ label: p.name, value: p.id })),
                  ]}
                  className="w-full"
                />
              </div>
              <Upload
                maxCount={1}
                accept=".xml"
                beforeUpload={(file) => {
                  handleUpload(file);
                  return false;
                }}
                disabled={loading}
              >
                <Button
                  icon={<UploadOutlined />}
                  size="large"
                  loading={loading}
                  block
                  className="h-10"
                >
                  {loading ? 'Scanning...' : 'Upload pom.xml'}
                </Button>
              </Upload>
            </Card>
          </Col>

          <Col xs={24} md={12}>
            <Card className="shadow-lg border-0 bg-stone-800">
              <h2 className="text-lg font-bold text-white mb-4">📋 Create Project</h2>
              <Button
                type="primary"
                icon={<PlusOutlined />}
                size="large"
                block
                className="h-10"
                onClick={() => {
                  // TODO: Open create project modal
                  message.info('Project creation coming soon');
                }}
              >
                New Project
              </Button>
            </Card>
          </Col>
        </Row>

        {scanResults && (
          <Card className="shadow-lg border-0 bg-stone-800 mb-8">
            <Row gutter={[16, 16]}>
              <Col xs={12} sm={8}>
                <Statistic
                  title={<span className="text-gray-400">Total Dependencies</span>}
                  value={scanResults.totalDependencies}
                  valueStyle={{ color: '#1890ff' }}
                />
              </Col>
              <Col xs={12} sm={8}>
                <Statistic
                  title={<span className="text-gray-400">Vulnerable</span>}
                  value={scanResults.vulnerableDependencies}
                  valueStyle={{ color: '#ff4d4f' }}
                />
              </Col>
              <Col xs={12} sm={8}>
                <Statistic
                  title={<span className="text-gray-400">Safe</span>}
                  value={scanResults.totalDependencies - scanResults.vulnerableDependencies}
                  valueStyle={{ color: '#52c41a' }}
                />
              </Col>
            </Row>
          </Card>
        )}
      </div>

      <Modal
        title="🔒 Select Vulnerabilities to Track"
        open={isModalVisible}
        width={900}
        onOk={handleTrackVulnerabilities}
        onCancel={() => setIsModalVisible(false)}
        okText="Track Selected"
        cancelText="Cancel"
        okButtonProps={{ loading }}
      >
        {!scanResults || scanResults.results.length === 0 ? (
          <Empty description="No vulnerabilities found" />
        ) : (
          <div className="space-y-6 max-h-96 overflow-y-auto">
            {scanResults.results
              .filter((dep) => dep.hasVulnerability)
              .map((dep) => (
                <div key={dep.dependencyId} className="border border-gray-300 rounded p-4">
                  <h3 className="font-bold text-lg mb-3">
                    📦 {dep.groupId}:{dep.artifactId}:{dep.version}
                  </h3>
                  <Table
                    columns={vulnerabilityColumns}
                    dataSource={dep.vulnerabilities}
                    rowKey={(record) => `${record.dependencyId}-${record.vulnerabilityId}`}
                    pagination={false}
                    size="small"
                  />
                </div>
              ))}
          </div>
        )}
      </Modal>
    </div>
  );
};

