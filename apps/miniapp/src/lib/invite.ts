/** 邀请码输入规范化：与服务端字符集 ABCDEFGHJKMNPQRSTUVWXYZ23456789 对齐。 */
export const INVITE_CODE_PATTERN = /^[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{8}$/;

/** 8 位易读码：大写、过滤易混淆字符（0/O/1/I/L 不在合法字符集内）。 */
export function normalizeInviteCode(value: string): string {
  return value
    .toUpperCase()
    .replace(/[^0-9A-Z]/g, '')
    .replace(/[0OI1L]/g, '')
    .slice(0, 8);
}

export function isCompleteInviteCode(value: string): boolean {
  return INVITE_CODE_PATTERN.test(value);
}
