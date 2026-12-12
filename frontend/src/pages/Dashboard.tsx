import React, { useEffect, useState } from 'react';
import {
  Alert,
  Button,
  Card,
  Empty,
  Form,
  Input,
  Modal,
  Select,
  Skeleton,
  Space,
  Tag,
  Typography,
  message,
} from 'antd';
import {
  AppstoreOutlined,
  ArrowRightOutlined,
  PlusOutlined,
  SafetyCertificateOutlined,
} from '@ant-design/icons';
import apiClient from '../services/apiClient';
import { useNavigate } from 'react-router-dom';

const { Title, Text, Paragraph } = Typography;

interface Organization {
  id: number;
  name: string;
  role: string;
}

interface Product {
  id: number;
  name: string;
  description?: string;
  organizationId: number;
  createdAt: string;
}

interface ScanHistory {
  id: number;
  scannedAt: string;
}

interface FindingSummary {
  id: number;
  severity: string;
  status: string;
}

export const Dashboard: React.FC = () => {
  const navigate = useNavigate();
  const [organizations, setOrganizations] = useState<Organization[]>([]);
  const [products, setProducts] = useState<Product[]>([]);
  const [scanHistory, setScanHistory] = useState<ScanHistory[]>([]);
  const [findings, setFindings] = useState<FindingSummary[]>([]);
  const [selectedOrganizationId, setSelectedOrganizationId] = useState<number>();
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [createOpen, setCreateOpen] = useState(false);
  const [form] = Form.useForm<{ name: string; description?: string }>();

  useEffect(() => {
    void loadOrganizations();
  }, []);

  useEffect(() => {
    if (selectedOrganizationId !== undefined) {
      setProducts([]);
      setScanHistory([]);
      setFindings([]);
      void loadProducts(selectedOrganizationId);
      void loadScanHistory(selectedOrganizationId);
      void loadFindings(selectedOrganizationId);
    }
  }, [selectedOrganizationId]);

  const loadOrganizations = async () => {
    setLoading(true);
    try {
      const response = await apiClient.get<Organization[]>('/api/v1/organizations');
      setOrganizations(response.data);
      if (response.data.length > 0) {
        setSelectedOrganizationId(response.data[0].id);
      }
    } catch {
      message.error('Could not load your organizations.');
    } finally {
      setLoading(false);
    }
  };

  const loadProducts = async (organizationId: number) => {
    setLoading(true);
    try {
      const response = await apiClient.get<Product[]>('/api/v1/products', {
        params: { organizationId },
      });
      setProducts(response.data);
    } catch {
      setProducts([]);
      message.error('Could not load products for this organization.');
    } finally {
      setLoading(false);
    }
  };

  const loadScanHistory = async (organizationId: number) => {
    try {
      const response = await apiClient.get<ScanHistory[]>('/api/v1/vulnerabilities/scan-history', {
        params: { organizationId },
      });
      setScanHistory(response.data);
    } catch {
      setScanHistory([]);
      message.error('Could not load scan activity for this organization.');
    }
  };

  const loadFindings = async (organizationId: number) => {
    try {
      const response = await apiClient.get<FindingSummary[]>('/api/v1/vulnerabilities', { params: { organizationId } });
      setFindings(response.data);
    } catch {
      setFindings([]);
      message.error('Could not load security findings.');
    }
  };

  const createProduct = async (values: { name: string; description?: string }) => {
    if (selectedOrganizationId === undefined) return;
    setSaving(true);
    try {
      await apiClient.post('/api/v1/products', {
        ...values,
        organizationId: selectedOrganizationId,
      });
      message.success('Product added to your workspace.');
      setCreateOpen(false);
      form.resetFields();
      await loadProducts(selectedOrganizationId);
    } catch (error: any) {
      message.error(error.response?.data?.message ?? 'Could not create the product.');
    } finally {
      setSaving(false);
    }
  };

  const activeOrganization = organizations.find((item) => item.id === selectedOrganizationId);
  const canManageProducts = ['OWNER', 'ADMIN', 'SECURITY_ADMIN', 'SECURITY'].includes(
    activeOrganization?.role ?? '',
  );

  return (
    <div className="min-h-full bg-slate-50 px-8 py-9 max-sm:px-4">
      <div className="mx-auto max-w-7xl">
        <div className="mb-9 flex flex-wrap items-end justify-between gap-5">
          <div>
            <Text className="text-sm font-semibold uppercase tracking-[0.14em] !text-indigo-600">
              Security workspace
            </Text>
            <Title level={2} className="!mb-2 !mt-2 !text-slate-900">
              Products
            </Title>
            <Paragraph className="!mb-0 max-w-2xl !text-base !text-slate-500">
              Register the software your organization builds and bring product security into one
              workspace.
            </Paragraph>
          </div>
          <Space wrap>
            {organizations.length > 1 && (
              <Select
                aria-label="Organization"
                value={selectedOrganizationId}
                onChange={setSelectedOrganizationId}
                className="min-w-52"
                options={organizations.map((organization) => ({
                  label: organization.name,
                  value: organization.id,
                }))}
              />
            )}
            {canManageProducts && (
              <Button
                type="primary"
                icon={<PlusOutlined />}
                onClick={() => setCreateOpen(true)}
                className="!h-10 !rounded-lg !bg-indigo-600 !px-4"
              >
                Add product
              </Button>
            )}
          </Space>
        </div>

        {activeOrganization && (
          <Card className="!mb-7 !rounded-2xl !border-slate-200 !shadow-sm">
            <div className="flex flex-wrap items-center justify-between gap-4">
              <div className="flex items-center gap-4">
                <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-indigo-50 text-xl text-indigo-600">
                  <SafetyCertificateOutlined />
                </div>
                <div>
                  <Text className="block text-xs font-medium uppercase tracking-wide !text-slate-400">
                    Current organization
                  </Text>
                  <div className="mt-1 text-base font-semibold text-slate-900">
                    {activeOrganization.name}
                  </div>
                </div>
              </div>
              <Tag className="!rounded-full !border-indigo-100 !bg-indigo-50 !px-3 !py-1 !text-indigo-700">
                {activeOrganization.role.replace('_', ' ')}
              </Tag>
            </div>
          </Card>
        )}

        <div className="mb-6 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          <Card className="!rounded-2xl !border-slate-200 !shadow-sm">
            <Text className="!text-sm !text-slate-500">Registered products</Text>
            <div className="mt-2 flex items-end justify-between">
              <span className="text-3xl font-semibold tracking-tight text-slate-900">
                {loading ? '—' : products.length}
              </span>
              <AppstoreOutlined className="text-xl text-indigo-500" />
            </div>
          </Card>
          <Card className="!rounded-2xl !border-slate-200 !shadow-sm">
            <Text className="!text-sm !text-slate-500">Open findings</Text>
            <div className="mt-2 text-3xl font-semibold tracking-tight text-slate-900">
              {loading ? '—' : findings.filter(f => !['RESOLVED', 'CLOSED', 'RISK_ACCEPTED'].includes(f.status)).length}
            </div>
          </Card>
          <Card className="!rounded-2xl !border-slate-200 !shadow-sm">
            <Text className="!text-sm !text-slate-500">Critical findings</Text>
            <div className="mt-2 text-3xl font-semibold tracking-tight text-rose-600">
              {loading ? '—' : findings.filter(f => f.severity === 'CRITICAL' && !['RESOLVED', 'CLOSED', 'RISK_ACCEPTED'].includes(f.status)).length}
            </div>
          </Card>
          <Card className="!rounded-2xl !border-slate-200 !shadow-sm">
            <Text className="!text-sm !text-slate-500">Your dependency analyses</Text>
            <div className="mt-2 flex items-end justify-between">
              <span className="text-3xl font-semibold tracking-tight text-slate-900">
                {scanHistory.length}
              </span>
              <span className="text-xs text-slate-400">
                {scanHistory[0]
                  ? `Latest ${new Date(scanHistory[0].scannedAt).toLocaleDateString()}`
                  : 'No analyses yet'}
              </span>
            </div>
          </Card>
        </div>

        <div className="mb-4 flex items-center justify-between">
          <div>
            <Title level={4} className="!mb-1 !text-slate-900">Product inventory</Title>
            <Text className="!text-sm !text-slate-500">Products registered in this organization</Text>
          </div>
        </div>

        {loading ? (
          <Card className="!rounded-2xl !border-slate-200 !shadow-sm"><Skeleton active /></Card>
        ) : products.length === 0 ? (
          <Card className="!rounded-2xl !border-slate-200 !shadow-sm">
            {organizations.length === 0 ? (
              <Alert
                type="warning"
                showIcon
                message="No organization membership found"
                description="Ask an organization owner to invite your account, or register an organization to get started."
              />
            ) : (
              <Empty
                image={Empty.PRESENTED_IMAGE_SIMPLE}
                description={
                  <div>
                    <div className="font-medium text-slate-700">No products registered yet</div>
                    <div className="mt-1 text-sm text-slate-500">
                      Start with a product. Repository connections and scanning are the next setup steps.
                    </div>
                  </div>
                }
              >
                {canManageProducts && (
                  <Button type="primary" icon={<PlusOutlined />} onClick={() => setCreateOpen(true)}>
                    Register your first product
                  </Button>
                )}
              </Empty>
            )}
          </Card>
        ) : (
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            {products.map((product) => (
              <Card
                key={product.id}
                className="!rounded-2xl !border-slate-200 !shadow-sm transition-shadow hover:!shadow-md"
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-slate-100 text-lg text-slate-600">
                    <AppstoreOutlined />
                  </div>
                  <Tag className="!rounded-full !border-slate-200 !bg-slate-50 !text-slate-600">
                    Product
                  </Tag>
                </div>
                <Title level={5} className="!mb-1 !mt-5 !text-slate-900">{product.name}</Title>
                <Paragraph
                  ellipsis={{ rows: 2 }}
                  className="!mb-5 min-h-11 !text-sm !text-slate-500"
                >
                  {product.description || 'No product description provided.'}
                </Paragraph>
                <div className="flex items-center justify-between border-t border-slate-100 pt-4 text-xs text-slate-400">
                  <span>Added {new Date(product.createdAt).toLocaleDateString()}</span>
                  <Button
                    type="link"
                    size="small"
                    className="!px-0"
                    onClick={() => navigate('/scans')}
                  >
                    Analyze dependencies <ArrowRightOutlined />
                  </Button>
                </div>
              </Card>
            ))}
          </div>
        )}
      </div>

      <Modal
        title="Register a product"
        open={createOpen}
        onCancel={() => setCreateOpen(false)}
        onOk={() => form.submit()}
        confirmLoading={saving}
        okText="Create product"
      >
        <Paragraph className="!text-slate-500">
          Add a product to your organization. Repository setup and scanning can be configured as a
          later step.
        </Paragraph>
        <Form form={form} layout="vertical" onFinish={createProduct}>
          <Form.Item
            name="name"
            label="Product name"
            rules={[
              { required: true, message: 'Enter a product name' },
              { min: 2, max: 150, message: 'Use between 2 and 150 characters' },
            ]}
          >
            <Input placeholder="e.g. Customer Portal" maxLength={150} />
          </Form.Item>
          <Form.Item name="description" label="Description">
            <Input.TextArea rows={3} maxLength={2000} placeholder="What does this product do?" />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};
