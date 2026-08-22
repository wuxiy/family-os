import { describe, expect, it } from 'vitest';
import { isCompleteInviteCode, normalizeInviteCode } from '../invite';

describe('邀请码输入（AUTH-04 / 阶段差异 4：8 位且无昵称）', () => {
  it('小写输入自动大写', () => {
    expect(normalizeInviteCode('abcd2345')).toBe('ABCD2345');
  });

  it('过滤易混淆字符与分隔符', () => {
    expect(normalizeInviteCode('AB3D-E6H9')).toBe('AB3DE6H9');
    expect(normalizeInviteCode('0O1IL')).toBe('');
  });

  it('超长输入截断到 8 位', () => {
    expect(normalizeInviteCode('AB3DE6H9K2')).toBe('AB3DE6H9');
  });

  it('合法完整码通过校验', () => {
    expect(isCompleteInviteCode('AB3DE6H9')).toBe(true);
    expect(isCompleteInviteCode('ab3de6h9')).toBe(false);
    expect(isCompleteInviteCode('AB3DE6H')).toBe(false);
    expect(isCompleteInviteCode('AO3DE6H9')).toBe(false);
  });
});
