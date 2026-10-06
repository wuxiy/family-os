// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const { login, oidcEnabled, push } = vi.hoisted(() => ({ login: vi.fn(), oidcEnabled: vi.fn(), push: vi.fn() }));
vi.mock('@/lib/auth', () => ({ login, oidcEnabled }));
vi.mock('next/navigation', () => ({ useRouter: () => ({ push }) }));
import LoginPage from '../page';

beforeEach(() => { vi.clearAllMocks(); login.mockResolvedValue(undefined); oidcEnabled.mockResolvedValue(false); window.history.replaceState({}, '', '/login'); });
afterEach(cleanup);

describe('FamilyOS login', () => {
  it('shows unified login when configured while retaining the family password', async () => {
    oidcEnabled.mockResolvedValue(true);
    render(<LoginPage />);
    const unified = await screen.findByRole('link', { name: '通过工作站统一登录' });
    expect(unified.getAttribute('href')).toBe('/api/v1/auth/oidc/start');
    fireEvent.change(screen.getByLabelText('owner 密码'), { target: { value: 'test-family-password' } });
    fireEvent.click(screen.getByRole('button', { name: '进入工作台' }));
    await waitFor(() => expect(login).toHaveBeenCalledWith('test-family-password'));
    expect(push).toHaveBeenCalledWith('/');
  });

  it('keeps password recovery available if unified configuration cannot be fetched', async () => {
    oidcEnabled.mockRejectedValue(new Error('test outage'));
    render(<LoginPage />);
    await waitFor(() => expect(oidcEnabled).toHaveBeenCalled());
    expect(screen.queryByRole('link', { name: '通过工作站统一登录' })).toBeNull();
    fireEvent.change(screen.getByLabelText('owner 密码'), { target: { value: 'test-family-password' } });
    fireEvent.click(screen.getByRole('button', { name: '进入工作台' }));
    await waitFor(() => expect(push).toHaveBeenCalledWith('/'));
  });

  it.each(['https://other.example', '//other.example', '/\\other.example', '/\u0001other.example'])('rejects an unsafe next target %s', async (next) => {
    window.history.replaceState({}, '', `/login?next=${encodeURIComponent(next)}`);
    render(<LoginPage />);
    fireEvent.click(screen.getByRole('button', { name: '进入工作台' }));
    await waitFor(() => expect(push).toHaveBeenCalledWith('/'));
  });

  it('preserves a local return path after password login', async () => {
    window.history.replaceState({}, '', '/login?next=%2Ftasks%3Fscope%3Dtoday');
    render(<LoginPage />);
    fireEvent.click(screen.getByRole('button', { name: '进入工作台' }));
    await waitFor(() => expect(push).toHaveBeenCalledWith('/tasks?scope=today'));
  });
});
