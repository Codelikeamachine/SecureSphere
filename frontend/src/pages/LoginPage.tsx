import React, { useState, useEffect } from 'react';
import { Card, Form, Input, Button, message, Row, Col, Alert } from 'antd';
import { UserOutlined, LockOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import apiClient from '../services/apiClient';
import { setSession } from '../hooks/useSession';

export const LoginPage: React.FC = () => {
  const [form] = Form.useForm();
  const navigate = useNavigate();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    // Check if already logged in
    const token = localStorage.getItem('vultracker.session');
    if (token) {
      try {
        const session = JSON.parse(token);
        if (session.token) {
          navigate(session.passwordSetupRequired ? '/first-login-password' : '/dashboard');
        }
      } catch (e) {
        // Invalid session, continue to login
      }
    }
  }, [navigate]);

  const onFinish = async (values: { username: string; password: string }) => {
    setError(null);
    setLoading(true);

    try {
      const response = await apiClient.post('/api/v1/auth/login', {
        username: values.username,
        password: values.password,
      });

      const { accessToken, username, roles, passwordSetupRequired } = response.data;

      setSession({
        token: accessToken,
        username,
        roles: roles ?? [],
        passwordSetupRequired: Boolean(passwordSetupRequired),
      });

      if (passwordSetupRequired) {
        message.info('Set your password to continue');
        navigate('/first-login-password');
        return;
      }

      message.success(`Welcome, ${username}!`);
      navigate('/dashboard');
    } catch (error: any) {
      const errorMsg =
        error.response?.data?.message || error.message || 'Login failed. Please try again.';
      setError(errorMsg);
      message.error(errorMsg);
      console.error('Login error:', error);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-gradient-to-br from-blue-600 via-purple-600 to-pink-500 flex items-center justify-center p-4">
      <Row gutter={[32, 32]} justify="center" align="middle" className="w-full max-w-5xl">
        {/* Left - Marketing */}
        <Col xs={24} md={12} className="text-white">
          <div className="space-y-6">
            <h1 className="text-5xl font-bold">VulTracker</h1>
            <p className="text-xl text-white/90">
              Enterprise Vulnerability Management Platform
            </p>

            <div className="space-y-4 mt-8">
              <div className="flex items-start gap-3">
                <div className="text-3xl">🔐</div>
                <div>
                  <h3 className="font-bold text-lg">Secure Authentication</h3>
                  <p className="text-white/80">Session-based, enterprise-grade security</p>
                </div>
              </div>

              <div className="flex items-start gap-3">
                <div className="text-3xl">👥</div>
                <div>
                  <h3 className="font-bold text-lg">Role-Based Access</h3>
                  <p className="text-white/80">Admin, Security, Developer, Viewer roles</p>
                </div>
              </div>

              <div className="flex items-start gap-3">
                <div className="text-3xl">📊</div>
                <div>
                  <h3 className="font-bold text-lg">Real-time Tracking</h3>
                  <p className="text-white/80">Monitor CVEs and manage vulnerabilities</p>
                </div>
              </div>

              <div className="flex items-start gap-3">
                <div className="text-3xl">🎯</div>
                <div>
                  <h3 className="font-bold text-lg">Project Management</h3>
                  <p className="text-white/80">Organize and track by project</p>
                </div>
              </div>
            </div>
          </div>
        </Col>

        {/* Right - Form */}
        <Col xs={24} sm={20} md={12}>
          <Card className="shadow-2xl rounded-lg" style={{ backgroundColor: '#ffffff' }}>
            <div className="text-center mb-8">
              <h2 className="text-3xl font-bold text-gray-900">Login</h2>
              <p className="text-gray-600 mt-2">Enter your credentials to continue</p>
            </div>

            {error && <Alert message={error} type="error" showIcon className="mb-4" />}

            <Form
              form={form}
              layout="vertical"
              onFinish={onFinish}
              autoComplete="off"
              disabled={loading}
            >
              <Form.Item
                label="Username"
                name="username"
                rules={[
                  { required: true, message: 'Username is required' },
                  { min: 2, message: 'Username must be at least 2 characters' },
                ]}
              >
                <Input
                  prefix={<UserOutlined />}
                  placeholder="Enter username (min 2 chars)"
                  size="large"
                />
              </Form.Item>

              <Form.Item
                label="Password"
                name="password"
                rules={[
                  { required: true, message: 'Password is required' },
                  { min: 4, message: 'Password must be at least 4 characters' },
                ]}
              >
                <Input.Password
                  prefix={<LockOutlined />}
                  placeholder="Enter password (min 4 chars)"
                  size="large"
                />
              </Form.Item>

              <Form.Item>
                <Button
                  type="primary"
                  htmlType="submit"
                  block
                  size="large"
                  loading={loading}
                  style={{ backgroundColor: '#7c3aed', borderColor: '#7c3aed' }}
                >
                  {loading ? 'Signing In...' : 'Sign In'}
                </Button>
              </Form.Item>
            </Form>

            <div className="text-center pt-4 border-t border-gray-200">
              <p className="text-gray-600">
                Don't have an account?{' '}
                <a href="/register" className="text-blue-600 font-bold hover:underline">
                  Register here
                </a>
              </p>
            </div>

            {/* Demo Credentials */}
            <div className="mt-6 p-4 bg-blue-50 rounded-lg border border-blue-200">
              <p className="text-sm text-blue-900 font-semibold mb-2">First Login Credentials:</p>
              <p className="text-sm text-blue-800">Super Admin Username: <code>sa</code></p>
              <p className="text-sm text-blue-800">Use the temporary password sent to your email.</p>
            </div>
          </Card>
        </Col>
      </Row>
    </div>
  );
};

