import React, { useState } from 'react';
import { Alert, Button, Card, Form, Input, message, Typography } from 'antd';
import { MailOutlined, UserOutlined } from '@ant-design/icons';
import { Link, useNavigate } from 'react-router-dom';
import apiClient from '../services/apiClient';

const { Text, Title } = Typography;

interface RegistrationValues {
  organizationName: string;
  username: string;
  email: string;
  password: string;
  confirmPassword: string;
}

export const RegisterPage: React.FC = () => {
  const [form] = Form.useForm<RegistrationValues>();
  const navigate = useNavigate();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const onFinish = async (values: RegistrationValues) => {
    setError(null);
    setLoading(true);
    try {
      await apiClient.post('/api/v1/auth/register', values);
      message.success('Account and organization created. You can now sign in.');
      navigate('/login');
    } catch (requestError: any) {
      const errorMessage =
        requestError.response?.data?.message ?? 'Registration failed. Please try again.';
      setError(errorMessage);
      message.error(errorMessage);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="flex min-h-screen bg-slate-950">
      <section className="hidden w-1/2 flex-col justify-between p-12 text-white lg:flex">
        <div className="flex items-center gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-indigo-500 text-xl font-bold">S</div>
          <span className="text-lg font-semibold">SecureSphere</span>
        </div>
        <div className="max-w-xl">
          <div className="mb-5 text-sm font-semibold uppercase tracking-[0.2em] text-indigo-300">
            A clear view of product risk
          </div>
          <h1 className="mb-5 text-5xl font-semibold leading-tight tracking-tight">
            Start with a secure workspace for your organization.
          </h1>
          <p className="text-lg leading-8 text-slate-300">
            Create an organization, add products, and bring your security and engineering teams together.
          </p>
        </div>
        <Text className="!text-xs !text-slate-500">SecureSphere · Secure Every Product. Manage Every Risk.</Text>
      </section>

      <main className="flex flex-1 items-center justify-center bg-slate-50 px-5 py-12">
        <Card className="w-full max-w-lg !rounded-2xl !border-slate-200 !shadow-xl !shadow-slate-200/50">
          <div className="mb-7">
            <div className="mb-2 flex items-center gap-2 lg:hidden">
              <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-indigo-600 font-bold text-white">S</span>
              <span className="font-semibold text-slate-900">SecureSphere</span>
            </div>
            <Title level={3} className="!mb-2 !text-slate-900">Create your organization</Title>
            <Text className="!text-slate-500">Your account will become the initial organization owner.</Text>
          </div>

          {error && <Alert message={error} type="error" showIcon className="!mb-5" />}

          <Form form={form} layout="vertical" onFinish={onFinish} disabled={loading}>
            <Form.Item
              label="Organization name"
              name="organizationName"
              rules={[
                { required: true, message: 'Enter your organization name' },
                { min: 2, max: 150, message: 'Use between 2 and 150 characters' },
              ]}
            >
              <Input placeholder="e.g. Northstar Labs" size="large" maxLength={150} />
            </Form.Item>
            <Form.Item
              label="Username"
              name="username"
              rules={[
                { required: true, message: 'Choose a username' },
                { min: 3, max: 20, message: 'Use between 3 and 20 characters' },
              ]}
            >
              <Input prefix={<UserOutlined />} placeholder="Choose a username" size="large" />
            </Form.Item>
            <Form.Item
              label="Work email"
              name="email"
              rules={[
                { required: true, message: 'Enter your email address' },
                { type: 'email', message: 'Enter a valid email address' },
              ]}
            >
              <Input prefix={<MailOutlined />} placeholder="you@company.com" size="large" />
            </Form.Item>

            <Form.Item
              label="Password"
              name="password"
              rules={[
                { required: true, message: 'Choose a password' },
                { min: 8, max: 72, message: 'Use between 8 and 72 characters' },
              ]}
            >
              <Input.Password placeholder="Create a password" size="large" autoComplete="new-password" />
            </Form.Item>
            <Form.Item
              label="Confirm password"
              name="confirmPassword"
              dependencies={['password']}
              rules={[
                { required: true, message: 'Confirm your password' },
                ({ getFieldValue }) => ({
                  validator(_, value) {
                    if (!value || getFieldValue('password') === value) return Promise.resolve();
                    return Promise.reject(new Error('Passwords do not match'));
                  },
                }),
              ]}
            >
              <Input.Password placeholder="Confirm your password" size="large" autoComplete="new-password" />
            </Form.Item>
            <Button
              type="primary"
              htmlType="submit"
              block
              size="large"
              loading={loading}
              className="!h-11 !rounded-lg !bg-indigo-600"
            >
              Create organization
            </Button>
          </Form>

          <div className="mt-5 border-t border-slate-100 pt-5 text-center text-sm text-slate-500">
            Already have an account? <Link to="/login" className="font-semibold text-indigo-600">Sign in</Link>
          </div>
        </Card>
      </main>
    </div>
  );
};
