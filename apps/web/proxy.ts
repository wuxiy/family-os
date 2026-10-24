import { NextResponse, type NextRequest } from 'next/server';

// 服务端会话门槛：Owner Web 未携带 familyos_token cookie 时直接跳登录页，
// 不再依赖页面首个 API 401 触发跳转（API 不可达/反代未路由 /api 时依然生效）。
// 仅校验 cookie 存在性；过期/无效令牌仍由 api-client 的 401 跳转兜底。
const SESSION_COOKIE = 'familyos_token';

export function proxy(request: NextRequest) {
  if (request.cookies.has(SESSION_COOKIE)) {
    return NextResponse.next();
  }
  const target = request.nextUrl.pathname + request.nextUrl.search;
  const loginUrl = request.nextUrl.clone();
  loginUrl.pathname = '/login';
  loginUrl.search = `next=${encodeURIComponent(target)}`;
  return NextResponse.redirect(loginUrl);
}

export const config = {
  // 排除 Next 内部资源、静态文件与登录页本身（否则会重定向循环）。
  matcher: ['/((?!_next|api|fonts/|favicon\\.ico|icon\\.svg|manifest\\.webmanifest|login).*)'],
};
