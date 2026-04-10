import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
    Card,
    Row,
    Col,
    Button,
    Upload,
    message,
    Select,
    Statistic,
    Typography,
    Layout,
} from 'antd';
import { UploadOutlined, UserOutlined, BugOutlined, SearchOutlined } from '@ant-design/icons';
import type { UploadFile } from 'antd/es/upload/interface';
import apiClient from '../services/apiClient';

const { Title } = Typography;
const { Content } = Layout;

interface Project {
    id: number;
    name: string;
}

interface DashboardSummary {
    totalVulnerabilities: number;
    severityDistribution: {
        [key: string]: number;
    };
    fixRate: number;
    agingVulnerabilities: number;
    projectHealthScore: number;
}

export const Dashboard: React.FC = () => {
    const [projects, setProjects] = useState<Project[]>([]);
    const [selectedProjectId, setSelectedProjectId] = useState<number | null>(null);
    const [loading, setLoading] = useState(false);
    const [summary, setSummary] = useState<DashboardSummary | null>(null);
    const navigate = useNavigate();

    useEffect(() => {
        loadProjects();
        fetchDashboardSummary();
    }, []);

    const loadProjects = async () => {
        try {
            const response = await apiClient.get('/api/projects');
            setProjects(response.data);
        } catch (error: any) {
            message.error('Failed to load projects');
        }
    };

    const fetchDashboardSummary = async () => {
        try {
            const response = await apiClient.get('/api/dashboard/summary');
            setSummary(response.data);
        } catch (error: any) {
            message.error('Failed to load dashboard summary');
        }
    };

    const handleUpload = async (file: UploadFile) => {
        if (!selectedProjectId) {
            message.warning('Please select a project first');
            return;
        }

        setLoading(true);
        const formData = new FormData();
        formData.append('file', file as any);
        formData.append('projectId', selectedProjectId.toString());

        try {
            await apiClient.post('/api/scan/upload-pom', formData, {
                headers: { 'Content-Type': 'multipart/form-data' },
            });
            message.success('Scan successful!');
            navigate('/vulnerabilities');
        } catch (error: any) {
            message.error(error.response?.data?.message || 'Scan failed');
        } finally {
            setLoading(false);
        }
    };

    return (
        <Layout style={{ padding: '24px' }}>
            <Content>
                <Title level={2}>Vulnerability Management Dashboard</Title>
                <Row gutter={[16, 16]} style={{ marginBottom: '24px' }}>
                    <Col span={8}>
                        <Select
                            placeholder="Select a Project"
                            style={{ width: '100%' }}
                            onChange={(value) => setSelectedProjectId(value)}
                            value={selectedProjectId}
                        >
                            {projects.map((project) => (
                                <Select.Option key={project.id} value={project.id}>
                                    {project.name}
                                </Select.Option>
                            ))}
                        </Select>
                    </Col>
                    <Col span={8}>
                        <Upload
                            beforeUpload={() => false}
                            onChange={({ file }) => handleUpload(file as UploadFile)}
                            showUploadList={false}
                            disabled={!selectedProjectId || loading}
                        >
                            <Button icon={<UploadOutlined />} loading={loading} block>
                                Upload POM File
                            </Button>
                        </Upload>
                    </Col>
                </Row>

                {summary && (
                    <Row gutter={[16, 16]} style={{ marginBottom: '24px' }}>
                        <Col span={6}>
                            <Card>
                                <Statistic title="Total Vulnerabilities" value={summary.totalVulnerabilities} />
                            </Card>
                        </Col>
                        <Col span={6}>
                            <Card>
                                <Statistic title="Project Health Score" value={`${summary.projectHealthScore}%`} />
                            </Card>
                        </Col>
                        <Col span={6}>
                            <Card>
                                <Statistic title="Fix Rate" value={`${summary.fixRate}%`} />
                            </Card>
                        </Col>
                        <Col span={6}>
                            <Card>
                                <Statistic title="Aging Vulnerabilities" value={summary.agingVulnerabilities} />
                            </Card>
                        </Col>
                    </Row>
                )}

                <Row gutter={[16, 16]}>
                    <Col span={8}>
                        <Button
                            type="primary"
                            icon={<UserOutlined />}
                            block
                            onClick={() => navigate('/admin/users')}
                        >
                            Manage Users
                        </Button>
                    </Col>
                    <Col span={8}>
                        <Button
                            type="primary"
                            icon={<BugOutlined />}
                            block
                            onClick={() => navigate('/vulnerabilities')}
                        >
                            View Vulnerabilities
                        </Button>
                    </Col>
                    <Col span={8}>
                        <Button
                            type="primary"
                            icon={<SearchOutlined />}
                            block
                            onClick={() => navigate('/cve-search')}
                        >
                            CVE Search
                        </Button>
                    </Col>
                </Row>
            </Content>
        </Layout>
    );
};

