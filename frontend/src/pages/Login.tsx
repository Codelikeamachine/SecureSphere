import React, { useState } from 'react';
import { Form, Input, Button, Card, message, Row, Col, Divider, Typography } from 'antd';
import { LockOutlined, UserOutlined, ShieldOutlined } from '@ant-design/icons';
import { useNavigate, Link } from 'react-router-dom';
import apiClient from '../services/apiClient';
import { setSession } from '../hooks/useSession';

const { Title, Text, Paragraph } = Typography;

export const Login: React.FC = () => {
  const [form] = Form.useForm();
  const navigate = useNavigate();
  const [loading, setLoading] = useState(false);

  const onFinish = async (values: { username: string; password: string }) => {
    setLoading(true);
    try {
      const response = await apiClient.post('/api/auth/login', values);
      const { sessionToken, username, role } = response.data;
      
      setSession({
        token: sessionToken,
        username,
        role,
      });
      
      message.success(`Welcome back, ${username}!`);
      navigate('/dashboard');
    } catch (error: any) {
      const errorMsg = error.response?.data?.message || 'Login failed. Please check your credentials.';
      message.error(errorMsg);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-950 via-purple-950 to-slate-900 flex items-center justify-center p-4">
      <Row gutter={[32, 32]} justify="center" align="middle" style={{ width: '100%' }} className="max-w-6xl">
        {/* Left Side - Features */}
        <Col xs={24} md={12}>
          <div className="text-white space-y-8">
            <div>
              <div className="flex items-center gap-3 mb-4">
                <ShieldOutlined style={{ fontSize: '32px', color: '#8b5cf6' }} />
                <Title level={1} className="!text-white !m-0">Vulnerability Tracker</Title>
              </div>
              <Paragraph className="!text-gray-300 !text-lg">
                Enterprise-grade dependency vulnerability management
              </Paragraph>
            </div>

            <Divider className="!border-gray-700" />

            <div className="space-y-6">
              <div className="flex gap-4">
                <ShieldOutlined className="text-purple-400" style={{ fontSize: '24px', flexShrink: 0 }} />
                <div>
                  <Title level={5} className="!text-white">Secure Session Management</Title>
                  <Text className="!text-gray-400">Enterprise-grade authentication with secure session tokens</Text>
                </div>
              </div>

              <div className="flex gap-4">
                <ShieldOutlined className="text-purple-400" style={{ fontSize: '24px', flexShrink: 0 }} />
                <div>
                  <Title level={5} className="!text-white">Role-Based Access Control</Title>
                  <Text className="!text-gray-400">Admin, Security, Developer, and Viewer roles</Text>
                </div>
              </div>

              <div className="flex gap-4">
                <ShieldOutlined className="text-purple-400" style={{ fontSize: '24px', flexShrink: 0 }} />
                <div>
                  <Title level={5} className="!text-white">Real-time Vulnerability Tracking</Title>
                  <Text className="!text-gray-400">Monitor CVEs and track remediation status</Text>
                </div>
              </div>

              <div className="flex gap-4">
                <ShieldOutlined className="text-purple-400" style={{ fontSize: '24px', flexShrink: 0 }} />
                <div>
                  <Title level={5} className="!text-white">Maven Integration</Title>
                  <Text className="!text-gray-400">Scan pom.xml files and identify vulnerable dependencies</Text>
                </div>
              </div>
            </div>
          </div>
        </Col>

        {/* Right Side - Login Form */}
        <Col xs={24} sm={20} md={12}>
          <Card 
            className="shadow-2xl border-0" 
            style={{ backgroundColor: '#1f2937', borderRadius: '12px' }}
          >
            <div className="text-center mb-8">
              <Title level={2} className="!text-white !mb-2">Login to Your Account</Title>
              <Text className="!text-gray-400">Continue with your credentials</Text>
            </div>

            <Form
              form={form}
              layout="vertical"
              onFinish={onFinish}
              autoComplete="off"
              size="large"
            >
              <Form.Item
                label={<span className="!text-gray-300">Username</span>}
                name="username"
                rules={[
                  { required: true, message: 'Please enter your username' },
                  { min: 2, message: 'Username must be at least 2 characters' },
                ]}
              >
                <Input
                  prefix={<UserOutlined />}
                  placeholder="Enter your username"
                  disabled={loading}
                  style={{ backgroundColor: '#111827', color: 'white', borderColor: '#374151' }}
                />
              </Form.Item>

              <Form.Item
                label={<span className="!text-gray-300">Password</span>}
                name="password"
                rules={[
                  { required: true, message: 'Please enter your password' },
                  { min: 4, message: 'Password must be at least 4 characters' },
                ]}
              >
                <Input.Password
                  prefix={<LockOutlined />}
                  placeholder="Enter your password"
                  disabled={loading}
                  style={{ backgroundColor: '#111827', borderColor: '#374151' }}
                />
              </Form.Item>

              <Form.Item>
                <Button
                  type="primary"
                  htmlType="submit"
                  block
                  loading={loading}
                  style={{ 
                    height: '40px',
                    fontSize: '16px',
                    fontWeight: 'bold',
                    backgroundColor: '#8b5cf6',
                    borderColor: '#8b5cf6'
                  }}
                >
                  {loading ? 'Signing In...' : 'Sign In'}
                </Button>
              </Form.Item>
            </Form>

            <Divider className="!border-gray-700" />

            <div className="text-center">
              <Text className="!text-gray-400">Don't have an account? </Text>
              <Link to="/register" className="text-purple-400 font-semibold hover:text-purple-300 transition">
                Register here
              </Link>
            </div>

            <div className="mt-6 p-4 bg-blue-900 rounded-lg border border-blue-700">
              <Text className="!text-blue-200 text-xs">
                <strong>Demo Credentials:</strong><br />
                Username: demo | Password: demo
              </Text>
            </div>
          </Card>
        </Col>
      </Row>
    </div>
  );
};

