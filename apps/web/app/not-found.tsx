import Link from 'next/link';

export default function NotFound() {
  return (
    <div className="page-stack">
      <section className="panel form-grid">
        <h1 className="panel-title">页面不存在</h1>
        <p className="muted">你访问的页面不存在或已移动。</p>
        <div className="button-row">
          <Link className="button button-primary" href="/">
            回首页
          </Link>
        </div>
      </section>
    </div>
  );
}
