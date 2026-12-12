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
  groupId: string;
  artifactId: string;
  version: string;
  hasVulnerability: boolean;
}

interface ScanResponse {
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

  const scanManifest: UploadProps['beforeUpload'] = (file) => {
    if (!productId) {
      message.warning('Select a product before submitting a manifest.');
      return Upload.LIST_IGNORE;
    }
    if (!file.name.toLowerCase().endsWith('.xml')) {
      message.error('Upload a Maven pom.xml file.');
      return Upload.LIST_IGNORE;
    }
    setManifest(file);
    return false;
  };

  const submitManifest = async () => {
    if (!manifest || !productId) {
      message.warning('Choose a product and a pom.xml file first.');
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
      displayResults(response.data);
      message.success(`Discovered ${response.data.totalDependencies} Maven dependencies.`);
    } catch (error: any) {
      message.error(error.response?.data?.message ?? 'Manifest analysis failed.');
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
      displayResults(response.data);
      form.resetFields();
      message.success('Dependency added to the scan inventory.');
    } catch (error: any) {
      message.error(error.response?.data?.message ?? 'Could not add this dependency.');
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
    {
      title: 'Vulnerability matching',
      key: 'matching',
      render: () => <Tag color="default">Not available</Tag>,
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
              Analyze Maven manifests or record dependencies manually. Scans currently discover
              dependencies only; CVE matching is not enabled.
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
          message="Dependency discovery only"
          description="The current scan engine does not query vulnerability intelligence. A zero vulnerability count is not evidence that a product is secure."
        />

        <Card className="!mb-6 !rounded-2xl !border-slate-200 !shadow-sm">
          <div className="grid gap-4 sm:grid-cols-2">
            {organizations.length > 1 && (
              <div>
                <Text className="mb-2 block text-sm font-medium text-slate-700">Organization</Text>
                <Select
                  className="w-full"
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
                      <Title level={5} className="!text-slate-900">Analyze a pom.xml</Title>
                      <Paragraph className="!text-slate-500">
                        Extract direct dependencies with explicit group, artifact, and version fields.
                        Maven property versions and transitive resolution are not evaluated yet.
                      </Paragraph>
                      <Space wrap>
                        <Upload
                          accept=".xml"
                          maxCount={1}
                          beforeUpload={scanManifest}
                          onRemove={() => setManifest(undefined)}
                          fileList={manifest ? [{
                            uid: manifest.name,
                            name: manifest.name,
                            status: 'done' as const,
                          }] : []}
                        >
                          <Button icon={<CloudUploadOutlined />}>Choose pom.xml</Button>
                        </Upload>
                        <Button
                          type="primary"
                          icon={<FileSearchOutlined />}
                          onClick={() => void submitManifest()}
                          loading={scanning}
                          disabled={!manifest || !selectedProduct}
                          className="!bg-indigo-600"
                        >
                          Analyze manifest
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
              <Tag color="gold">CVE matching not enabled</Tag>
            </div>
            <Table
              rowKey={(row) => `${row.groupId}:${row.artifactId}:${row.version}`}
              dataSource={result.results}
              pagination={{ pageSize: 10, showSizeChanger: true }}
              scroll={{ x: true }}
              columns={[
                { title: 'Package', key: 'package', render: (_, row) => `${row.groupId}:${row.artifactId}` },
                { title: 'Version', dataIndex: 'version', key: 'version' },
                { title: 'Analysis result', key: 'status', render: () => 'Inventory captured' },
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
