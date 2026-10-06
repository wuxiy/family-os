import { afterEach, describe, expect, it, vi } from 'vitest';
import { GET, HEAD } from '../../app/api/v1/auth/oidc/[action]/route';

afterEach(() => { vi.unstubAllGlobals(); vi.unstubAllEnvs(); vi.restoreAllMocks(); });

describe('OIDC proxy', () => {
  it('preserves callback parameters, browser binding, and separate session cookies', async () => {
    vi.stubEnv('FAMILYOS_API_INTERNAL_BASE_URL', 'http://api:8080');
    const response = new Response('', { status: 302, headers: { Location: 'http://api:8080/' } });
    response.headers.append('Set-Cookie', '__Host-familyos-oidc=; Path=/; Secure; HttpOnly; Max-Age=0');
    response.headers.append('Set-Cookie', 'familyos_token=synthetic-session; Path=/; Secure; HttpOnly');
    const upstream = vi.fn().mockResolvedValue(response);
    vi.stubGlobal('fetch', upstream);
    const result = await GET(new Request('https://app.example/api/v1/auth/oidc/callback?code=synthetic-code&state=synthetic-state',
      { headers: { cookie: '__Host-familyos-oidc=synthetic-binding' } }), { params: Promise.resolve({ action: 'callback' }) });
    expect(result.status).toBe(302);
    expect(result.headers.get('location')).toBe('/');
    expect(result.headers.get('cache-control')).toBe('no-store');
    expect(result.headers.getSetCookie()).toHaveLength(2);
    const [target, options] = upstream.mock.calls[0];
    expect(target.toString()).toBe('http://api:8080/api/v1/auth/oidc/callback?code=synthetic-code&state=synthetic-state');
    expect(options).toMatchObject({ redirect: 'manual', cache: 'no-store', headers: { cookie: '__Host-familyos-oidc=synthetic-binding' } });
  });

  it('preserves the IdP authorization redirect and never forwards client-supplied start parameters', async () => {
    const upstream = vi.fn().mockResolvedValue(new Response('', { status: 302,
      headers: { Location: 'https://idp.example/authorize?state=synthetic-state' } }));
    vi.stubGlobal('fetch', upstream);
    const result = await GET(new Request('https://app.example/api/v1/auth/oidc/start?redirect_uri=https://other.example'),
      { params: Promise.resolve({ action: 'start' }) });
    expect(result.headers.get('location')).toBe('https://idp.example/authorize?state=synthetic-state');
    expect(upstream.mock.calls[0][0].search).toBe('');
  });

  it('never logs or reflects callback credentials on outage', async () => {
    const log = vi.spyOn(console, 'error').mockImplementation(() => {});
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new Error('upstream failed code=sentinel state=sentinel')));
    const result = await GET(new Request('https://app.example/api/v1/auth/oidc/callback?code=sentinel&state=sentinel'),
      { params: Promise.resolve({ action: 'callback' }) });
    expect(result.status).toBe(503);
    expect(await result.text()).not.toContain('sentinel');
    expect(log).not.toHaveBeenCalled();
    expect(result.headers.getSetCookie()).toHaveLength(0);
  });

  it('rejects unknown paths and prevents HEAD from starting a login', async () => {
    const upstream = vi.fn(); vi.stubGlobal('fetch', upstream);
    const result = await GET(new Request('https://app.example/api/v1/auth/oidc/other'),
      { params: Promise.resolve({ action: 'other' }) });
    expect(result.status).toBe(404);
    expect(HEAD().status).toBe(401);
    expect(upstream).not.toHaveBeenCalled();
  });

  it('discards session cookies and redirects if reading the upstream body fails', async () => {
    const response = new Response('', { status: 302, headers: { Location: '/' } });
    response.headers.append('Set-Cookie', 'familyos_token=synthetic-session; Secure; HttpOnly');
    vi.spyOn(response, 'arrayBuffer').mockRejectedValue(new Error('test truncated response'));
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(response));
    const result = await GET(new Request('https://app.example/api/v1/auth/oidc/callback'),
      { params: Promise.resolve({ action: 'callback' }) });
    expect(result.status).toBe(503);
    expect(result.headers.getSetCookie()).toHaveLength(0);
    expect(result.headers.get('location')).toBeNull();
  });
});
