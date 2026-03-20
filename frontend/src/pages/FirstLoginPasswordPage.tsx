import React, { useMemo, useState } from 'react';
import { Alert, Button, Card, Form, Input, message } from 'antd';
import { LockOutlined, UserOutlined } from '@ant-design/icons';
import { useNavigate, useSearchParams } from 'react-router-dom';
import apiClient from '../services/apiClient';
import { setSession } from '../hooks/useSession';

export const FirstLoginPasswordPage: React.FC = () => {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const username = useMemo(() => searchParams.get('username') ?? '', [searchParams]);

  const onFinish = async (values: { username: string; password: string; confirmPassword: string }) => {
    if (values.password !== values.confirmPassword) {
      setError('Passwords do not match');
      return;
    }

    setError(null);
    setLoading(true);
    try {
      const response = await apiClient.post('/api/v1/auth/first-login-password', {
        username: values.username,
        password: values.password,
      });

      const { accessToken, username: responseUsername, role } = response.data;
      setSession({ token: accessToken, username: responseUsername, role });
      message.success('Password set successfully');
      navigate('/dashboard');
    } catch (err: any) {
      const msg = err.response?.data?.message || 'Failed to set password';
      setError(msg);
      message.error(msg);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-gray-100 flex items-center justify-center p-4">
      <Card title="Set Your Password" className="w-full max-w-md shadow-lg">
        {error && <Alert type="error" message={error} showIcon className="mb-4" />}
        <Form
          layout="vertical"
          initialValues={{ username }}
          onFinish={onFinish}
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
            <Input prefix={<UserOutlined />} />
          </Form.Item>

          <Form.Item
            label="New Password"
            name="password"
            rules={[
              { required: true, message: 'Password is required' },
              { min: 4, message: 'Password must be at least 4 characters' },
            ]}
          >
            <Input.Password prefix={<LockOutlined />} />
          </Form.Item>

          <Form.Item
            label="Confirm Password"
            name="confirmPassword"
            rules={[
              { required: true, message: 'Please confirm your password' },
              { min: 4, message: 'Password must be at least 4 characters' },
            ]}
          >
            <Input.Password prefix={<LockOutlined />} />
          </Form.Item>

          <Button type="primary" htmlType="submit" block loading={loading}>
            Save Password
          </Button>
        </Form>
      </Card>
    </div>
  );
};

