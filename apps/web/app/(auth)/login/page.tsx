'use client';

import { KeyRound, LogIn } from 'lucide-react';
import { useRouter } from 'next/navigation';
import { FormEvent, useState } from 'react';
import { ApiException } from '@/lib/api-client';
import { login } from '@/lib/auth';

export default function LoginPage() {
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const router = useRouter();

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setLoading(true);
    setError('');
    try {
      await login(password);
      const next = new URLSearchParams(window.location.search).get('next');
      router.push(safeNextPath(next));
    } catch (err) {
      setError(loginErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }

  return (
    <main className="auth-page">
      <form className="auth-card form-grid" onSubmit={submit}>
        <div>
          <div className="brand" style={{ padding: 0 }}>
            <span className="brand-mark">F</span>
            <span>FamilyOS</span>
          </div>
          <p className="muted">私人家庭工作台</p>
        </div>
        <label className="field">
          <span>
            <KeyRound size={15} /> owner 密码
          </span>
          <input
            className="input"
            type="password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            autoFocus
          />
        </label>
        {error ? <p style={{ color: 'var(--danger)', margin: 0 }}>{error}</p> : null}
        <button className="button button-primary" disabled={loading}>
          <LogIn size={17} />
          {loading ? '进入中' : '进入工作台'}
        </button>
      </form>
    </main>
  );
}

function safeNextPath(value: string | null) {
  if (!value || !value.startsWith('/') || value.startsWith('//')) {
    return '/';
  }
  return value;
}

function loginErrorMessage(err: unknown) {
  if (err instanceof ApiException) {
    if (err.error.code === 'NETWORK_ERROR') {
      return '无法连接后端服务，请确认 API 已启动。';
    }
    if (err.error.code === 'UNAUTHORIZED') {
      return err.error.message;
    }
  }
  return '服务器开小差了，请稍后重试';
}
