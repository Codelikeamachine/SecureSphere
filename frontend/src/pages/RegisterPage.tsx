import React, { useState } from 'react';
import { Card, Form, Input, Button, message, Row, Col, Alert } from 'antd';
import { UserOutlined, LockOutlined, MailOutlined } from '@ant-design/icons';
import { useNavigate, Link } from 'react-router-dom';
import apiClient from '../services/apiClient';

export const RegisterPage: React.FC = () => {
  const [form] = Form.useForm();
  const navigate = useNavigate();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const onFinish = async (values: {
    username: string;
    email: string;
    password: string;
    confirmPassword: string;
  }) => {
    setError(null);

    if (values.password !== values.confirmPassword) {
      setError('Passwords do not match');
      return;
    }

    setLoading(true);

    try {
      await apiClient.post('/api/v1/auth/register', {
        username: values.username,
        email: values.email,
        password: values.password,
      });

      message.success('Registration successful! Please login.');
      navigate('/login');
    } catch (error: any) {
      const errorMsg = error.response?.data?.message || 'Registration failed. Please try again.';
      setError(errorMsg);
      message.error(errorMsg);
      console.error('Register error:', error);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-gradient-to-br from-green-600 via-blue-600 to-purple-600 flex items-center justify-center p-4">
      <Row gutter={[32, 32]} justify="center" align="middle" className="w-full max-w-5xl">
        {/* Left - Marketing */}
        <Col xs={24} md={12} className="text-white">
          <div className="space-y-6">
            <h1 className="text-5xl font-bold">Join VulTracker</h1>
            <p className="text-xl text-white/90">
              Manage vulnerabilities with ease
            </p>

            <div className="space-y-4 mt-8">
              <div className="flex items-start gap-3">
                <div className="text-3xl">✅</div>
                <div>
                  <h3 className="font-bold text-lg">Quick Setup</h3>
                  <p className="text-white/80">Get started in seconds</p>
                </div>
              </div>

              <div className="flex items-start gap-3">
                <div className="text-3xl">🔒</div>
                <div>
                  <h3 className="font-bold text-lg">Secure</h3>
                  <p className="text-white/80">Enterprise-grade security</p>
                </div>
              </div>

              <div className="flex items-start gap-3">
                <div className="text-3xl">📊</div>
                <div>
                  <h3 className="font-bold text-lg">Track Everything</h3>
                  <p className="text-white/80">Manage all vulnerabilities</p>
                </div>
              </div>
            </div>
          </div>
        </Col>

        {/* Right - Form */}
        <Col xs={24} sm={20} md={12}>
          <Card className="shadow-2xl rounded-lg" style={{ backgroundColor: '#ffffff' }}>
            <div className="text-center mb-8">
              <h2 className="text-3xl font-bold text-gray-900">Create Account</h2>
              <p className="text-gray-600 mt-2">Join VulTracker today</p>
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
                  { max: 50, message: 'Username must be less than 50 characters' },
                ]}
              >
                <Input
                  prefix={<UserOutlined />}
                  placeholder="Choose username (min 2 chars)"
                  size="large"
                />
              </Form.Item>

              <Form.Item
                label="Email"
                name="email"
                rules={[
                  { required: true, message: 'Email is required' },
                  { type: 'email', message: 'Please enter a valid email' },
                ]}
              >
                <Input
                  prefix={<MailOutlined />}
                  placeholder="Enter email address"
                  size="large"
                  type="email"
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

              <Form.Item
                label="Confirm Password"
                name="confirmPassword"
                rules={[
                  { required: true, message: 'Please confirm password' },
                ]}
              >
                <Input.Password
                  prefix={<LockOutlined />}
                  placeholder="Confirm password"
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
                  style={{ backgroundColor: '#10b981', borderColor: '#10b981' }}
                >
                  {loading ? 'Creating Account...' : 'Create Account'}
                </Button>
              </Form.Item>
            </Form>

            <div className="text-center pt-4 border-t border-gray-200">
              <p className="text-gray-600">
                Already have an account?{' '}
                <Link to="/login" className="text-blue-600 font-bold hover:underline">
                  Login here
                </Link>
              </p>
            </div>
          </Card>
        </Col>
      </Row>
    </div>
  );
};

