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
    <main id="main-content" className="auth-page" tabIndex={-1}>
      <section className="auth-intro" aria-label="FamilyOS">
        <div className="brand auth-brand">
          <span className="brand-mark" aria-hidden="true">F</span>
          <span className="brand-copy">FamilyOS<small>私人家庭工作台</small></span>
        </div>
        <div className="auth-intro-copy">
          <p className="section-label">记录 · 行动 · 记忆</p>
          <h2>把今天记下来。</h2>
          <p>从一段真实的记录开始，<br />留住一家人值得记住的瞬间。</p>
        </div>
        <p className="auth-footnote">AI 提出建议，决定留给你。</p>
      </section>
      <form className="auth-card form-grid" onSubmit={submit}>
        <div className="auth-heading">
          <h1>回到家庭工作台</h1>
          <p className="muted">{unifiedLogin ? '选择你习惯的方式进入。' : '使用家庭密码进入。'}</p>
        </div>
        {unifiedLogin ? (
          <>
            <a className="button button-primary" href="/api/v1/auth/oidc/start">
              <LogIn size={17} /> 通过工作站统一登录
            </a>
            <div className="auth-divider"><span>或使用家庭密码</span></div>
          </>
        ) : null}
        <label className="field">
          <span>
            <KeyRound size={15} /> owner 密码
          </span>
          <input
            className="input"
            type="password"
            autoComplete="current-password"
            aria-invalid={error ? true : undefined}
            aria-describedby={error ? 'login-error' : undefined}
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            autoFocus
          />
        </label>
        {error ? <p id="login-error" className="field-error" role="alert">{error}</p> : null}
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
