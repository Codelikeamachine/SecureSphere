import React, { useState } from 'react';
import {
  Card,
  Row,
  Col,
  Input,
  Button,
  Empty,
  message,
  Spin,
  Table,
  Tag,
  Space,
} from 'antd';
import { SearchOutlined } from '@ant-design/icons';
import apiClient from '../services/apiClient';

interface SearchResult {
  dependencyId: number;
  vulnerabilityId: number;
  cveId: string;
  description: string;
  severity: string;
  cvssScore: number;
  affectedVersionRange: string;
  safeVersion: string;
}

export const CveSearch: React.FC = () => {
  const [searchQuery, setSearchQuery] = useState<string>('');
  const [results, setResults] = useState<SearchResult[]>([]);
  const [loading, setLoading] = useState(false);
  const [hasSearched, setHasSearched] = useState(false);

  const handleSearch = async (query: string) => {
    if (!query.trim()) {
      message.warning('Please enter a search query');
      return;
    }

    setLoading(true);
    setHasSearched(true);
    try {
      const response = await apiClient.get('/api/search', {
        params: { query: query.trim() },
      });
      setResults(response.data);
      if (response.data.length === 0) {
        message.info('No vulnerabilities found');
      }
    } catch (error: any) {
      message.error(error.response?.data?.message || 'Search failed');
    } finally {
      setLoading(false);
    }
  };

  const handleKeyPress = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Enter') {
      handleSearch(searchQuery);
    }
  };

  const severityColor: Record<string, string> = {
    CRITICAL: 'red',
    HIGH: 'orange',
    MEDIUM: 'gold',
    LOW: 'cyan',
  };

  const columns = [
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
      render: (text: string) => (
        <Tag color={severityColor[text]} className="text-xs font-bold">
          {text}
        </Tag>
      ),
    },
    {
      title: 'CVSS Score',
      dataIndex: 'cvssScore',
      key: 'cvssScore',
      render: (score: number) => {
        const color = score >= 9 ? 'red' : score >= 7 ? 'orange' : score >= 4 ? 'gold' : 'green';
        return (
          <span className={`font-bold`} style={{ color }}>
            {score?.toFixed(1) || 'N/A'}
          </span>
        );
      },
    },
    {
      title: 'Affected Versions',
      dataIndex: 'affectedVersionRange',
      key: 'affectedVersionRange',
      render: (text: string) => <span className="text-sm">{text || 'N/A'}</span>,
    },
    {
      title: 'Safe Version',
      dataIndex: 'safeVersion',
      key: 'safeVersion',
      render: (text: string) => (
        <span className="text-green-600 font-bold">{text || 'N/A'}</span>
      ),
    },
  ];

  return (
    <div className="p-6 min-h-screen bg-stone-900">
      <div className="max-w-7xl mx-auto">
        {/* Header */}
        <Row gutter={[24, 24]} className="mb-8">
          <Col xs={24}>
            <Card className="shadow-lg border-0 bg-gradient-to-r from-purple-900 to-indigo-900">
              <h1 className="text-3xl font-bold text-white mb-2">🔍 CVE Explorer</h1>
              <p className="text-gray-300">
                Search the CVE database by CVE ID or dependency name
              </p>
            </Card>
          </Col>
        </Row>

        {/* Search Box */}
        <Row gutter={[24, 24]} className="mb-8">
          <Col xs={24}>
            <Card className="shadow-lg border-0 bg-stone-800">
              <Space direction="vertical" style={{ width: '100%' }} size="large">
                <div>
                  <label className="block text-sm font-semibold text-gray-300 mb-2">
                    Search by CVE ID or Dependency
                  </label>
                  <Input
                    placeholder="e.g., CVE-2024-1234 or org.springframework:spring-core"
                    size="large"
                    prefix={<SearchOutlined />}
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    onKeyPress={handleKeyPress}
                    disabled={loading}
                  />
                </div>
                <Button
                  type="primary"
                  size="large"
                  onClick={() => handleSearch(searchQuery)}
                  loading={loading}
                  icon={<SearchOutlined />}
                  block
                  className="h-10"
                >
                  {loading ? 'Searching...' : 'Search'}
                </Button>
              </Space>
            </Card>
          </Col>
        </Row>

        {/* Results */}
        {loading ? (
          <div className="text-center py-12">
            <Spin size="large" />
            <p className="text-gray-400 mt-4">Searching CVE database...</p>
          </div>
        ) : !hasSearched ? (
          <Card className="shadow-lg border-0 bg-stone-800">
            <Empty
              description="Start searching to discover CVEs"
              style={{ marginTop: 48, marginBottom: 48 }}
            />
          </Card>
        ) : results.length === 0 ? (
          <Card className="shadow-lg border-0 bg-stone-800">
            <Empty description="No CVEs found matching your search" />
          </Card>
        ) : (
          <Row gutter={[24, 24]}>
            <Col xs={24}>
              <Card className="shadow-lg border-0 bg-stone-800">
                <h2 className="text-xl font-bold text-white mb-4">
                  Found {results.length} Vulnerabilit{results.length === 1 ? 'y' : 'ies'}
                </h2>
                <Table
                  columns={columns}
                  dataSource={results}
                  rowKey={(record) => `${record.vulnerabilityId}`}
                  pagination={{
                    pageSize: 20,
                    showSizeChanger: true,
                    showTotal: (total) => `Total ${total} CVEs`,
                  }}
                  scroll={{ x: 1000 }}
                />
              </Card>
            </Col>
          </Row>
        )}

        {/* Info Box */}
        <Row gutter={[24, 24]} className="mt-8">
          <Col xs={24}>
            <Card className="shadow-lg border-0 bg-stone-800">
              <h3 className="text-lg font-bold text-white mb-3">💡 Search Tips</h3>
              <ul className="text-gray-300 space-y-2">
                <li>✓ Search by CVE ID: <span className="font-mono bg-gray-700 px-2 py-1 rounded">CVE-2024-1234</span></li>
                <li>✓ Search by dependency: <span className="font-mono bg-gray-700 px-2 py-1 rounded">org.springframework</span></li>
                <li>✓ Partial matches work: <span className="font-mono bg-gray-700 px-2 py-1 rounded">spring</span></li>
                <li>✓ Results include severity, CVSS scores, and safe versions</li>
              </ul>
            </Card>
          </Col>
        </Row>
      </div>
    </div>
  );
};

