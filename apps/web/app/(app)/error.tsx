'use client';

import Link from 'next/link';

export default function AppError({ reset }: { error: Error; reset: () => void }) {
  return (
    <div className="page-stack">
      <section className="panel form-grid">
        <h1 className="panel-title">页面出错了</h1>
        <p className="muted">页面显示异常，请重试。如果刚刚提交过内容，请刷新后核对。</p>
        <div className="button-row">
          <button className="button button-primary" type="button" onClick={reset}>
            重试
          </button>
          <Link className="button button-secondary" href="/">
            回首页
          </Link>
        </div>
      </section>
    </div>
  );
}
