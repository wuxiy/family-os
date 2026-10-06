const actions = new Set(['config', 'start', 'callback']);

export async function GET(request: Request, context: { params: Promise<{ action: string }> }) {
  const headers = new Headers({ 'Cache-Control': 'no-store', 'Referrer-Policy': 'no-referrer' });
  try {
    const { action } = await context.params;
    if (!actions.has(action)) return new Response(null, { status: 404, headers });
    const backend = process.env.FAMILYOS_API_INTERNAL_BASE_URL || 'http://127.0.0.1:8080';
    const target = new URL(`/api/v1/auth/oidc/${action}`, backend);
    if (action === 'callback') target.search = new URL(request.url).search;
    const upstream = await fetch(target, {
      method: 'GET', redirect: 'manual', cache: 'no-store',
      headers: { cookie: request.headers.get('cookie') ?? '', accept: 'application/json' },
      signal: AbortSignal.timeout(35_000),
    });
    const body = await upstream.arrayBuffer();
    const type = upstream.headers.get('content-type');
    if (type) headers.set('Content-Type', type);
    const location = upstream.headers.get('location');
    // Servlet redirects can expand "/" against the internal API origin.
    if (location) headers.set('Location', action === 'callback' ? '/' : location);
    for (const cookie of upstream.headers.getSetCookie()) headers.append('Set-Cookie', cookie);
    return new Response(body, { status: upstream.status, headers });
  } catch {
    // Errors can contain authorization codes and must never be logged or reflected.
    return new Response('统一登录暂不可用，请返回登录页使用家庭密码。', { status: 503, headers });
  }
}

export function HEAD() {
  return new Response(null, { status: 401, headers: { 'Cache-Control': 'no-store' } });
}
