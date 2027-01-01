import React, { useEffect, useMemo, useState } from 'react';
import {
  Alert,
  Button,
  Card,
  Empty,
  Form,
  Input,
  Select,
  Skeleton,
  Space,
  Table,
  Tabs,
  Tag,
  Typography,
  Upload,
  message,
} from 'antd';
import {
  CloudUploadOutlined,
  FileSearchOutlined,
  PlusOutlined,
  ReloadOutlined,
} from '@ant-design/icons';
import type { UploadProps } from 'antd';
import apiClient from '../services/apiClient';

const { Title, Text, Paragraph } = Typography;

interface Organization {
  id: number;
  name: string;
  role: string;
}

interface Product {
  id: number;
  name: string;
  organizationId: number;
}

interface ScanResult {
  dependencyId: number;
  ecosystem: string;
  groupId: string;
  artifactId: string;
  version: string;
  hasVulnerability: boolean;
  vulnerabilities: Array<{ cveId: string; severity: string; cvssScore?: number; safeVersion?: string }>;
}

interface ScanResponse {
  scanId: number;
  status: string;
  errorMessage?: string;
  totalDependencies: number;
  vulnerableDependencies: number;
  results: ScanResult[];
}

interface ScanHistory {
  id: number;
  projectId: number;
  projectName?: string;
  totalDependencies: number;
  vulnerableCount: number;
  scannedAt: string;
  status: string;
}

export const ScansPage: React.FC = () => {
  const [form] = Form.useForm<{ groupId: string; artifactId: string; version: string }>();
  const [organizations, setOrganizations] = useState<Organization[]>([]);
  const [products, setProducts] = useState<Product[]>([]);
  const [history, setHistory] = useState<ScanHistory[]>([]);
  const [organizationId, setOrganizationId] = useState<number>();
  const [productId, setProductId] = useState<number>();
  const [loading, setLoading] = useState(true);
  const [scanning, setScanning] = useState(false);
  const [result, setResult] = useState<ScanResponse>();
  const [manifest, setManifest] = useState<File>();

  useEffect(() => {
    void loadWorkspace();
  }, []);

  useEffect(() => {
    if (organizationId !== undefined) {
      setHistory([]);
      setProducts([]);
      setProductId(undefined);
      setResult(undefined);
      setManifest(undefined);
      void loadProducts(organizationId);
      void loadHistory(organizationId);
    }
  }, [organizationId]);

  const selectedProduct = useMemo(
    () => products.find((product) => product.id === productId),
    [products, productId],
  );

  const loadWorkspace = async () => {
    setLoading(true);
    try {
      const organizationResponse = await apiClient.get<Organization[]>('/api/v1/organizations');
      setOrganizations(organizationResponse.data);
      if (organizationResponse.data.length > 0) {
        setOrganizationId(organizationResponse.data[0].id);
      } else {
        setHistory([]);
      }
    } catch {
      message.error('Could not load scan workspace data.');
    } finally {
      setLoading(false);
    }
  };

  const loadProducts = async (id: number) => {
    setLoading(true);
    try {
      const response = await apiClient.get<Product[]>('/api/v1/products', {
        params: { organizationId: id },
      });
      setProducts(response.data);
      setProductId(response.data[0]?.id);
    } catch {
      setProducts([]);
      setProductId(undefined);
      message.error('Could not load products for this organization.');
    } finally {
      setLoading(false);
    }
  };

  const loadHistory = async (id: number) => {
    try {
      const response = await apiClient.get<ScanHistory[]>('/api/v1/vulnerabilities/scan-history', {
        params: { organizationId: id },
      });
      setHistory(response.data);
    } catch {
      message.error('Could not refresh scan history.');
    }
  };

  const displayResults = (response: ScanResponse) => {
    setResult(response);
    if (organizationId !== undefined) void loadHistory(organizationId);
  };

  const waitForScan = async (scanId: number) => {
    for (let attempt = 0; attempt < 120; attempt += 1) {
      await new Promise(resolve => window.setTimeout(resolve, 1000));
      const response = await apiClient.get<ScanResponse>(`/api/v1/scan/${scanId}`);
      if (response.data.status === 'COMPLETED') {
        displayResults(response.data);
        message.success(`Scan complete: ${response.data.totalDependencies} dependencies checked, ${response.data.vulnerableDependencies} with advisories.`);
        return;
      }
      if (response.data.status === 'FAILED') throw new Error(response.data.errorMessage || 'Scan failed.');
    }
    message.info('The scan is still running. Its status will appear in scan history.');
  };

  const scanManifest: UploadProps['beforeUpload'] = (file) => {
    if (!productId) {
      message.warning('Select a product before submitting a manifest.');
      return Upload.LIST_IGNORE;
    }
    if (!['pom.xml', 'package-lock.json', 'requirements.txt'].includes(file.name.toLowerCase())) {
      message.error('Choose pom.xml, package-lock.json, or requirements.txt.');
      return Upload.LIST_IGNORE;
    }
    setManifest(file);
    return false;
  };

  const submitManifest = async () => {
    if (!manifest || !productId) {
      message.warning('Choose a product and a supported manifest first.');
      return;
    }
    const body = new FormData();
    body.append('file', manifest);
    body.append('projectId', String(productId));
    setScanning(true);
    try {
      const response = await apiClient.post<ScanResponse>('/api/v1/scan/upload-pom', body, {
        headers: { 'Content-Type': 'multipart/form-data' },
      });
      message.info('Scan queued. Checking progress…');
      await waitForScan(response.data.scanId);
    } catch (error: any) {
      message.error(error.response?.data?.message ?? error.message ?? 'Manifest analysis failed.');
    } finally {
      setScanning(false);
    }
  };

  const submitManualDependency = async (values: {
    groupId: string;
    artifactId: string;
    version: string;
  }) => {
    if (!productId) {
      message.warning('Select a product first.');
      return;
    }
    setScanning(true);
    try {
      const response = await apiClient.post<ScanResponse>('/api/v1/scan/manual', {
        projectId: productId,
        dependencies: [values],
      });
      message.info('Scan queued. Checking progress…');
      await waitForScan(response.data.scanId);
      form.resetFields();
    } catch (error: any) {
      message.error(error.response?.data?.message ?? error.message ?? 'Could not add this dependency.');
    } finally {
      setScanning(false);
    }
  };

  const historyColumns = [
    {
      title: 'Product',
      dataIndex: 'projectName',
      key: 'product',
      render: (name: string | undefined, row: ScanHistory) => name || `Product #${row.projectId}`,
    },
    {
      title: 'Dependencies discovered',
      dataIndex: 'totalDependencies',
      key: 'dependencies',
    },
    {
      title: 'Analysis date',
      dataIndex: 'scannedAt',
      key: 'scannedAt',
      render: (value: string) => new Date(value).toLocaleString(),
    },
    { title: 'Status', dataIndex: 'status', key: 'status', render: (status: string) => <Tag color={status === 'COMPLETED' ? 'green' : status === 'FAILED' ? 'red' : 'blue'}>{status}</Tag> },
    {
      title: 'Advisory findings',
      key: 'matching',
      render: (count: number) => count > 0 ? <Tag color="red">{count} components</Tag> : <Tag color="green">None found</Tag>,
      dataIndex: 'vulnerableCount',
    },
  ];

  return (
    <div className="min-h-full bg-slate-50 px-8 py-9 max-sm:px-4">
      <div className="mx-auto max-w-7xl">
        <div className="mb-8 flex flex-wrap items-end justify-between gap-5">
          <div>
            <Text className="text-sm font-semibold uppercase tracking-[0.14em] !text-indigo-600">
              Dependency inventory
            </Text>
            <Title level={2} className="!mb-2 !mt-2 !text-slate-900">Scans</Title>
            <Paragraph className="!mb-0 max-w-2xl !text-base !text-slate-500">
              Scan Maven, npm, and pinned Python manifests against version-specific OSV advisories.
            </Paragraph>
          </div>
          <Button icon={<ReloadOutlined />} onClick={() => void loadWorkspace()} loading={loading}>
            Refresh
          </Button>
        </div>

        <Alert
          className="!mb-6"
          type="warning"
          showIcon
          message="Dependency and advisory scan"
          description="Scans use OSV package identity and installed version matching. A zero result means no matching advisory was returned by OSV for this scan."
        />

        <Card className="!mb-6 !rounded-2xl !border-slate-200 !shadow-sm">
          <div className="grid gap-4 sm:grid-cols-2">
            {organizations.length > 1 && (
              <div>
                <Text className="mb-2 block text-sm font-medium text-slate-700">Organization</Text>
                <Select
                  className="w-full"
                  aria-label="Organization"
                  value={organizationId}
                  onChange={setOrganizationId}
                  options={organizations.map((organization) => ({
                    value: organization.id,
                    label: organization.name,
                  }))}
                />
              </div>
            )}
            <div className={organizations.length > 1 ? '' : 'sm:col-span-2'}>
              <Text className="mb-2 block text-sm font-medium text-slate-700">Product</Text>
              <Select
                className="w-full"
                placeholder="Select a product to analyze"
                value={productId}
                onChange={(id) => {
                  setProductId(id);
                  setResult(undefined);
                  setManifest(undefined);
                }}
                options={products.map((product) => ({ value: product.id, label: product.name }))}
                disabled={loading || products.length === 0}
              />
            </div>
          </div>
        </Card>

        {loading ? (
          <Card className="!rounded-2xl !border-slate-200"><Skeleton active /></Card>
        ) : products.length === 0 ? (
          <Card className="!rounded-2xl !border-slate-200 !shadow-sm">
            <Empty description="Create a product before starting a scan." />
          </Card>
        ) : (
          <Card className="!mb-6 !rounded-2xl !border-slate-200 !shadow-sm">
            <Tabs
              items={[
                {
                  key: 'pom',
                  label: <span><CloudUploadOutlined /> Maven manifest</span>,
                  children: (
                    <div className="max-w-2xl py-2">
                      <Title level={5} className="!text-slate-900">Analyze a dependency manifest</Title>
                      <Paragraph className="!text-slate-500">
                        Supported: Maven pom.xml, npm package-lock.json, and pinned Python requirements.txt.
                      </Paragraph>
                      <Space wrap>
                        <Upload
                          accept=".xml,.json,.txt"
                          maxCount={1}
                          beforeUpload={scanManifest}
                          onRemove={() => setManifest(undefined)}
                          fileList={manifest ? [{
                            uid: manifest.name,
                            name: manifest.name,
                            status: 'done' as const,
                          }] : []}
                        >
                          <Button icon={<CloudUploadOutlined />}>Choose manifest</Button>
                        </Upload>
                        <Button
                          type="primary"
                          icon={<FileSearchOutlined />}
                          onClick={() => void submitManifest()}
                          loading={scanning}
                          disabled={!manifest || !selectedProduct}
                          className="!bg-indigo-600"
                        >
                          Scan dependencies
                        </Button>
                      </Space>
                    </div>
                  ),
                },
                {
                  key: 'manual',
                  label: <span><PlusOutlined /> Add dependency</span>,
                  children: (
                    <div className="max-w-2xl py-2">
                      <Title level={5} className="!text-slate-900">Record a dependency</Title>
                      <Paragraph className="!text-slate-500">
                        Add one dependency to the selected product’s scan inventory.
                      </Paragraph>
                      <Form
                        form={form}
                        layout="vertical"
                        onFinish={submitManualDependency}
                        disabled={scanning || !selectedProduct}
                      >
                        <div className="grid gap-4 sm:grid-cols-3">
                          <Form.Item
                            label="Group ID"
                            name="groupId"
                            rules={[{ required: true, whitespace: true, message: 'Enter the group ID' }]}
                          >
                            <Input placeholder="org.example" />
                          </Form.Item>
                          <Form.Item
                            label="Artifact ID"
                            name="artifactId"
                            rules={[{ required: true, whitespace: true, message: 'Enter the artifact ID' }]}
                          >
                            <Input placeholder="library" />
                          </Form.Item>
                          <Form.Item
                            label="Version"
                            name="version"
                            rules={[{ required: true, whitespace: true, message: 'Enter the version' }]}
                          >
                            <Input placeholder="1.2.3" />
                          </Form.Item>
                        </div>
                        <Button
                          type="primary"
                          htmlType="submit"
                          loading={scanning}
                          disabled={!selectedProduct}
                          className="!bg-indigo-600"
                        >
                          Add to inventory
                        </Button>
                      </Form>
                    </div>
                  ),
                },
              ]}
            />
          </Card>
        )}

        {result && (
          <Card className="!mb-6 !rounded-2xl !border-slate-200 !shadow-sm">
            <div className="mb-5 flex flex-wrap items-start justify-between gap-3">
              <div>
                <Title level={4} className="!mb-1 !text-slate-900">Analysis complete</Title>
                <Text className="!text-slate-500">
                  {selectedProduct?.name}: {result.totalDependencies} dependencies discovered
                </Text>
              </div>
              <Tag color={result.vulnerableDependencies ? 'red' : 'green'}>
                {result.vulnerableDependencies ? `${result.vulnerableDependencies} components matched` : 'No matching advisory returned'}
              </Tag>
            </div>
            <Table
              rowKey={(row) => `${row.groupId}:${row.artifactId}:${row.version}`}
              dataSource={result.results}
              pagination={{ pageSize: 10, showSizeChanger: true }}
              scroll={{ x: true }}
              columns={[
                { title: 'Ecosystem', dataIndex: 'ecosystem', key: 'ecosystem' },
                { title: 'Package', key: 'package', render: (_, row) => row.artifactId },
                { title: 'Version', dataIndex: 'version', key: 'version' },
                { title: 'Findings', key: 'status', render: (_, row) => row.vulnerabilities?.length
                  ? <Space wrap>{row.vulnerabilities.map((v) => <Tag key={v.cveId} color={v.severity === 'CRITICAL' ? 'red' : v.severity === 'HIGH' ? 'orange' : 'gold'}>{v.cveId}</Tag>)}</Space>
                  : <Tag color="green">No matching OSV advisory</Tag> },
              ]}
            />
          </Card>
        )}

        <Card className="!rounded-2xl !border-slate-200 !shadow-sm">
          <div className="mb-4 flex items-center justify-between">
            <div>
              <Title level={4} className="!mb-1 !text-slate-900">Recent scan activity</Title>
              <Text className="!text-slate-500">Your dependency discovery history for this organization</Text>
            </div>
            <Button
              icon={<ReloadOutlined />}
              aria-label="Refresh scan history"
              onClick={() => organizationId !== undefined && void loadHistory(organizationId)}
            >
              Refresh
            </Button>
          </div>
          <Table
            rowKey="id"
            dataSource={history}
            columns={historyColumns}
            loading={loading}
            pagination={{ pageSize: 8, showSizeChanger: true }}
            scroll={{ x: true }}
            locale={{ emptyText: <Empty description="No scans recorded yet." /> }}
          />
        </Card>
      </div>
    </div>
  );
};
