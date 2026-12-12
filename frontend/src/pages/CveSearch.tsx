import React, { useState } from 'react';
import { Alert, Button, Card, Empty, Input, Table, Tag, Typography, message } from 'antd';
import { SearchOutlined } from '@ant-design/icons';
import apiClient from '../services/apiClient';

const { Paragraph, Text, Title } = Typography;

interface CveRecord {
  cveId: string;
  description: string;
  severity: string;
  cvssScore: number | null;
  published: string;
  lastModified: string;
}

const severityColors: Record<string, string> = {
  CRITICAL: 'red',
  HIGH: 'volcano',
  MEDIUM: 'gold',
  LOW: 'blue',
  UNKNOWN: 'default',
};

export const CveSearch: React.FC = () => {
  const [query, setQuery] = useState('');
  const [records, setRecords] = useState<CveRecord[]>([]);
  const [hasSearched, setHasSearched] = useState(false);
  const [loading, setLoading] = useState(false);

  const search = async () => {
    const value = query.trim();
    if (!value) {
      message.warning('Enter a CVE ID or keyword to search.');
      return;
    }

    setLoading(true);
    setHasSearched(true);
    try {
      const response = await apiClient.get<CveRecord[]>('/api/v1/search', {
        params: { query: value },
      });
      setRecords(response.data);
    } catch {
      setRecords([]);
      message.error('NVD search is unavailable. Please try again later.');
    } finally {
      setLoading(false);
    }
  };

  const columns = [
    {
      title: 'CVE',
      dataIndex: 'cveId',
      key: 'cveId',
      render: (id: string) => (
        <a
          href={`https://nvd.nist.gov/vuln/detail/${encodeURIComponent(id)}`}
          target="_blank"
          rel="noreferrer"
          className="font-mono font-semibold text-indigo-700"
        >
          {id}
        </a>
      ),
    },
    {
      title: 'Severity',
      dataIndex: 'severity',
      key: 'severity',
      render: (severity: string) => (
        <Tag color={severityColors[severity] ?? 'default'}>{severity || 'UNKNOWN'}</Tag>
      ),
    },
    {
      title: 'CVSS',
      dataIndex: 'cvssScore',
      key: 'cvssScore',
      render: (score: number | null) => score == null ? 'Not scored' : score.toFixed(1),
    },
    {
      title: 'Description',
      dataIndex: 'description',
      key: 'description',
      render: (description: string) => (
        <Paragraph ellipsis={{ rows: 2, expandable: true }} className="!mb-0 !max-w-2xl !text-slate-600">
          {description || 'No English description provided by NVD.'}
        </Paragraph>
      ),
    },
    {
      title: 'Published',
      dataIndex: 'published',
      key: 'published',
      render: (date: string) => date ? new Date(date).toLocaleDateString() : '—',
    },
  ];

  return (
    <div className="min-h-full bg-slate-50 px-8 py-9 max-sm:px-4">
      <div className="mx-auto max-w-7xl">
        <div className="mb-8">
          <Text className="text-sm font-semibold uppercase tracking-[0.14em] !text-indigo-600">
            Vulnerability intelligence
          </Text>
          <Title level={2} className="!mb-2 !mt-2 !text-slate-900">CVE explorer</Title>
          <Paragraph className="!mb-0 max-w-2xl !text-base !text-slate-500">
            Search public CVE records from the National Vulnerability Database. These results are
            informational and are not matched against your product dependencies.
          </Paragraph>
        </div>

        <Alert
          className="!mb-6"
          type="info"
          showIcon
          message="Public advisory search, not product assessment"
          description="A CVE search result does not establish that one of your products is affected. Dependency-to-advisory matching is not yet available."
        />

        <Card className="!mb-6 !rounded-2xl !border-slate-200 !shadow-sm">
          <div className="flex flex-col gap-3 sm:flex-row">
            <Input
              aria-label="Search NVD"
              size="large"
              maxLength={200}
              placeholder="Search a CVE ID or keyword"
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              onPressEnter={() => void search()}
              prefix={<SearchOutlined className="text-slate-400" />}
              disabled={loading}
            />
            <Button
              type="primary"
              size="large"
              icon={<SearchOutlined />}
              loading={loading}
              onClick={() => void search()}
              className="!bg-indigo-600"
            >
              Search NVD
            </Button>
          </div>
        </Card>

        <Card className="!rounded-2xl !border-slate-200 !shadow-sm">
          <div className="mb-4">
            <Title level={4} className="!mb-1 !text-slate-900">Search results</Title>
            <Text className="!text-slate-500">
              {hasSearched ? `${records.length} records returned` : 'Enter a keyword to search NVD'}
            </Text>
          </div>
          <Table
            rowKey="cveId"
            columns={columns}
            dataSource={records}
            loading={loading}
            pagination={{ pageSize: 10, showSizeChanger: true }}
            scroll={{ x: true }}
            locale={{
              emptyText: (
                <Empty description={hasSearched ? 'No matching NVD records.' : 'No search performed yet.'} />
              ),
            }}
          />
        </Card>
      </div>
    </div>
  );
};
