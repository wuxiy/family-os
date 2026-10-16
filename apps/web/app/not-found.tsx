import Link from 'next/link';

export default function NotFound() {
  return (
    <main id="main-content" className="standalone-state" tabIndex={-1}>
      <section className="form-grid">
        <span className="section-label">FamilyOS / 404</span>
        <h1 className="page-title">这一页没有找到</h1>
        <p className="muted">页面可能已移动。回到今日家庭，继续记录日常。</p>
        <div className="button-row">
          <Link className="button button-primary" href="/">
            回首页
          </Link>
        </div>
      </section>
    </main>
  );
}
