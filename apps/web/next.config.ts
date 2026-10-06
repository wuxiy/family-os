import type { NextConfig } from 'next';

const nextConfig: NextConfig = {
  transpilePackages: ['@family-os/types'],
  allowedDevOrigins: ['dev-familyos.cywu.heiyu.space'],
  // The NAS domain points to Web; existing business APIs use the same origin.
  async rewrites() {
    const backend = (process.env.FAMILYOS_API_INTERNAL_BASE_URL || 'http://127.0.0.1:8080').replace(/\/$/, '');
    // OIDC Route Handlers run before the general API fallback.
    return { fallback: [{ source: '/api/v1/:path*', destination: `${backend}/api/v1/:path*` }] };
  },
  // next dev request logs otherwise include the authorization code and state.
  logging: { incomingRequests: { ignore: [/^\/api\/v1\/auth\/oidc\/(start|callback)(?:\?|$)/] } },
};

export default nextConfig;
