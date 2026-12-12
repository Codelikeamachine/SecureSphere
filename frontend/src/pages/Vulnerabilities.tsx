import React from 'react';
import { Alert, Button, Card, Typography } from 'antd';
import { ArrowRightOutlined, SearchOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';

const { Paragraph, Text, Title } = Typography;

export const Vulnerabilities: React.FC = () => {
  const navigate = useNavigate();

  return (
    <div className="min-h-full bg-slate-50 px-8 py-9 max-sm:px-4">
      <div className="mx-auto max-w-5xl">
        <div className="mb-8">
          <Text className="text-sm font-semibold uppercase tracking-[0.14em] !text-indigo-600">
            Risk management
          </Text>
          <Title level={2} className="!mb-2 !mt-2 !text-slate-900">Vulnerability findings</Title>
          <Paragraph className="!mb-0 max-w-2xl !text-base !text-slate-500">
            Findings management will become available when dependency-to-advisory matching is
            implemented.
          </Paragraph>
        </div>

        <Alert
          className="!mb-6"
          type="warning"
          showIcon
          message="No vulnerability findings are currently produced"
          description="The current scanner records dependency inventory only. It does not determine whether dependencies are affected, and this workspace does not yet support vulnerability assignments, status changes, or remediation tracking."
        />

        <div className="grid gap-4 md:grid-cols-2">
          <Card className="!rounded-2xl !border-slate-200 !shadow-sm">
            <Title level={4} className="!text-slate-900">Analyze dependencies</Title>
            <Paragraph className="!text-slate-500">
              Capture Maven dependencies for a product. Analysis does not verify vulnerability status.
            </Paragraph>
            <Button
              type="primary"
              icon={<ArrowRightOutlined />}
              onClick={() => navigate('/scans')}
              className="!bg-indigo-600"
            >
              Open dependency scans
            </Button>
          </Card>
          <Card className="!rounded-2xl !border-slate-200 !shadow-sm">
            <Title level={4} className="!text-slate-900">Search public CVE records</Title>
            <Paragraph className="!text-slate-500">
              Query the NVD independently. Search results are not automatically linked to products.
            </Paragraph>
            <Button
              icon={<SearchOutlined />}
              onClick={() => navigate('/cve-search')}
            >
              Open CVE explorer
            </Button>
          </Card>
        </div>
      </div>
    </div>
  );
};
