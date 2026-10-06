'use client';

import { KeyRound, LogIn } from 'lucide-react';
import { useRouter } from 'next/navigation';
import { FormEvent, useEffect, useState } from 'react';
import { ApiException } from '@/lib/api-client';
import { login, oidcEnabled } from '@/lib/auth';

export default function LoginPage() {
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [unifiedLogin, setUnifiedLogin] = useState(false);
  const router = useRouter();

  useEffect(() => {
    const controller = new AbortController();
    oidcEnabled(controller.signal)
      .then((enabled) => { if (!controller.signal.aborted) setUnifiedLogin(enabled); })
      .catch(() => { /* The family password remains usable when SSO is unavailable. */ });
    return () => controller.abort();
  }, []);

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
        {unifiedLogin ? (
          <>
            <a className="button button-primary" href="/api/v1/auth/oidc/start">
              <LogIn size={17} /> 通过工作站统一登录
            </a>
            <p className="muted" style={{ margin: 0 }}>也可以使用家庭密码进入。</p>
          </>
        ) : null}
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
        <button className={`button ${unifiedLogin ? 'button-secondary' : 'button-primary'}`} disabled={loading}>
          <LogIn size={17} />
          {loading ? '进入中' : '进入工作台'}
        </button>
      </form>
    </main>
  );
}

function safeNextPath(value: string | null) {
  if (!value || !value.startsWith('/') || value.startsWith('//') || value.includes('\\')
    || Array.from(value).some((character) => character.charCodeAt(0) < 32)) {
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
