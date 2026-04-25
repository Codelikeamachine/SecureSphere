import React, { useEffect, useState } from 'react';
import { Alert, Button, Card, Form, Input, message } from 'antd';
import { LockOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import apiClient from '../services/apiClient';
import { setSession, useSession } from '../hooks/useSession';

export const FirstLoginPasswordPage: React.FC = () => {
  const navigate = useNavigate();
  const session = useSession();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!session.token) {
      navigate('/login', { replace: true });
      return;
    }
    if (!session.passwordSetupRequired) {
      navigate('/dashboard', { replace: true });
    }
  }, [navigate, session.passwordSetupRequired, session.token]);

  const onFinish = async (values: { password: string; confirmPassword: string }) => {
    if (values.password !== values.confirmPassword) {
      setError('Passwords do not match');
      return;
    }

    setError(null);
    setLoading(true);
    try {
      await apiClient.post('/api/v1/auth/set-password', {
        password: values.password,
      });

      setSession({
        token: session.token,
        username: session.username,
        roles: session.roles,
        passwordSetupRequired: false,
      });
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
          onFinish={onFinish}
          disabled={loading}
        >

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

