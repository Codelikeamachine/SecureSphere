import React, { useEffect, useState } from 'react';
import {
  Card,
  Row,
  Col,
  Button,
  Statistic,
  Table,
  Tag,
  Empty,
  message,
  Tabs,
  Spin,
} from 'antd';
import {
  UploadOutlined,
  PlusOutlined,
  FolderOutlined,
  BugOutlined,
  CheckCircleOutlined,
} from '@ant-design/icons';
import { useSession } from '../hooks/useSession';
import apiClient from '../services/apiClient';

interface Project {
  id: number;
  name: string;
  description?: string;
  createdAt: string;
  vulnerabilityCount?: number;
}

export const HomePage: React.FC = () => {
  const { username, role } = useSession();
  const [projects, setProjects] = useState<Project[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    loadProjects();
  }, []);

  const loadProjects = async () => {
    try {
      const response = await apiClient.get('/api/projects');
      setProjects(response.data || []);
    } catch (error) {
      console.error('Failed to load projects:', error);
      setProjects([]);
    } finally {
      setLoading(false);
    }
  };

  const projectColumns = [
    {
      title: 'Project Name',
      dataIndex: 'name',
      key: 'name',
      render: (text: string) => (
        <div className="flex items-center gap-2">
          <FolderOutlined className="text-blue-500" />
          <span>{text}</span>
        </div>
      ),
    },
    {
      title: 'Description',
      dataIndex: 'description',
      key: 'description',
      render: (text: string) => text || '-',
    },
    {
      title: 'Created',
      dataIndex: 'createdAt',
      key: 'createdAt',
      render: (date: string) => new Date(date).toLocaleDateString(),
    },
    {
      title: 'Action',
      key: 'action',
      render: (_: any, record: Project) => (
        <Button type="primary" size="small" onClick={() => handleSelectProject(record)}>
          View
        </Button>
      ),
    },
  ];

  const handleSelectProject = (project: Project) => {
    message.info(`Selected project: ${project.name}`);
    // Navigate to project details
  };

  const getRoleColor = (role: string) => {
    const colors: Record<string, string> = {
      ADMIN: 'red',
      SECURITY: 'orange',
      DEVELOPER: 'blue',
      VIEWER: 'cyan',
    };
    return colors[role] || 'blue';
  };

  return (
    <div className="min-h-screen bg-gray-50 p-6">
      <div className="max-w-7xl mx-auto">
        {/* Welcome Header */}
        <Row gutter={[16, 16]} className="mb-8">
          <Col xs={24}>
            <Card className="bg-gradient-to-r from-blue-600 to-purple-600 text-white rounded-lg">
              <div className="flex justify-between items-center">
                <div>
                  <h1 className="text-4xl font-bold mb-2">Welcome, {username}!</h1>
                  <p className="text-white/90">
                    Role: <Tag color={getRoleColor(role || '')}>{role}</Tag>
                  </p>
                </div>
                <div className="text-6xl">🔐</div>
              </div>
            </Card>
          </Col>
        </Row>

        {/* Stats */}
        <Row gutter={[16, 16]} className="mb-8">
          <Col xs={24} sm={12} md={6}>
            <Card>
              <Statistic
                title="Total Projects"
                value={projects.length}
                prefix={<FolderOutlined />}
                valueStyle={{ color: '#1890ff' }}
              />
            </Card>
          </Col>
          <Col xs={24} sm={12} md={6}>
            <Card>
              <Statistic
                title="Vulnerabilities"
                value={0}
                prefix={<BugOutlined />}
                valueStyle={{ color: '#ff4d4f' }}
              />
            </Card>
          </Col>
          <Col xs={24} sm={12} md={6}>
            <Card>
              <Statistic
                title="Fixed"
                value={0}
                prefix={<CheckCircleOutlined />}
                valueStyle={{ color: '#52c41a' }}
              />
            </Card>
          </Col>
          <Col xs={24} sm={12} md={6}>
            <Card>
              <Statistic title="Risk Score" value={0} suffix="%" valueStyle={{ color: '#faad14' }} />
            </Card>
          </Col>
        </Row>

        {/* Quick Actions */}
        <Row gutter={[16, 16]} className="mb-8">
          <Col xs={24}>
            <Card title="Quick Actions">
              <div className="flex flex-wrap gap-3">
                {(role === 'ADMIN' || role === 'SECURITY') && (
                  <>
                    <Button type="primary" icon={<UploadOutlined />} size="large">
                      Upload POM File
                    </Button>
                    <Button icon={<PlusOutlined />} size="large">
                      Add Vulnerability
                    </Button>
                  </>
                )}
                {role === 'ADMIN' && (
                  <Button type="dashed" size="large">
                    Manage Users
                  </Button>
                )}
                <Button size="large">View All Vulnerabilities</Button>
              </div>
            </Card>
          </Col>
        </Row>

        {/* Projects */}
        <Row gutter={[16, 16]}>
          <Col xs={24}>
            <Card title="Your Projects" loading={loading}>
              {projects.length === 0 ? (
                <Empty description="No projects found" />
              ) : (
                <Table columns={projectColumns} dataSource={projects} rowKey="id" pagination={false} />
              )}
            </Card>
          </Col>
        </Row>
      </div>
    </div>
  );
};

