import React, { useState } from 'react';
import { Alert, Button, Card, Form, Input, message, Typography } from 'antd';
import { LockOutlined, UserOutlined } from '@ant-design/icons';
import { Link, useNavigate } from 'react-router-dom';
import apiClient from '../services/apiClient';
import { setSession } from '../hooks/useSession';

const { Title, Text } = Typography;

export const LoginPage: React.FC = () => {
  const [form] = Form.useForm();
  const navigate = useNavigate();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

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
    <div className="flex min-h-screen bg-slate-950">
      <section className="relative hidden w-1/2 flex-col justify-between overflow-hidden bg-slate-950 p-12 text-white lg:flex">
        <div className="absolute -right-36 -top-32 h-[34rem] w-[34rem] rounded-full border border-indigo-400/20" />
        <div className="absolute -right-16 -top-12 h-[27rem] w-[27rem] rounded-full border border-indigo-400/20" />
        <div className="relative">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-indigo-500 text-xl font-bold">S</div>
            <span className="text-lg font-semibold">SecureSphere</span>
          </div>
        </div>
        <div className="relative max-w-xl">
          <div className="mb-5 text-sm font-semibold uppercase tracking-[0.2em] text-indigo-300">
            Product security, in one place
          </div>
          <h1 className="mb-5 text-5xl font-semibold leading-tight tracking-tight">
            Secure every product. Manage every risk.
          </h1>
          <p className="max-w-lg text-lg leading-8 text-slate-300">
            Bring your product portfolio into a workspace built for security and engineering teams.
          </p>
        </div>
        <Text className="relative !text-xs !text-slate-500">SecureSphere · Product security management</Text>
      </section>

      <main className="flex flex-1 items-center justify-center bg-slate-50 px-5 py-12">
        <Card className="w-full max-w-md !rounded-2xl !border-slate-200 !shadow-xl !shadow-slate-200/50">
          <div className="mb-8">
            <div className="mb-2 flex items-center gap-2 lg:hidden">
              <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-indigo-600 font-bold text-white">S</span>
              <span className="font-semibold text-slate-900">SecureSphere</span>
            </div>
            <Title level={3} className="!mb-2 !text-slate-900">Welcome back</Title>
            <Text className="!text-slate-500">Sign in to your product security workspace.</Text>
          </div>

          {error && <Alert message={error} type="error" showIcon className="!mb-5" />}

          <Form form={form} layout="vertical" onFinish={onFinish} autoComplete="on" disabled={loading}>
            <Form.Item
              label="Username"
              name="username"
              rules={[{ required: true, message: 'Enter your username' }]}
            >
              <Input prefix={<UserOutlined />} placeholder="Your username" size="large" />
            </Form.Item>

            <Form.Item
              label="Password"
              name="password"
              rules={[{ required: true, message: 'Enter your password' }]}
            >
              <Input.Password prefix={<LockOutlined />} placeholder="Your password" size="large" />
            </Form.Item>

            <Form.Item className="!mb-5 !mt-7">
              <Button
                type="primary"
                htmlType="submit"
                block
                size="large"
                loading={loading}
                className="!h-11 !rounded-lg !bg-indigo-600"
              >
                Sign in
              </Button>
            </Form.Item>
          </Form>

          <div className="border-t border-slate-100 pt-5 text-center text-sm text-slate-500">
            New to SecureSphere? <Link to="/register" className="font-semibold text-indigo-600">Create an organization</Link>
          </div>
        </Card>
      </main>
    </div>
  );
};
