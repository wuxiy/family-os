// @vitest-environment jsdom
import { afterEach, expect, vi, it } from 'vitest';
import { cleanup, render, screen, fireEvent, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import SummaryPage from '../summary/page';
import { api, ApiException } from '@/lib/api-client';

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

function showSummary(readFails: boolean, allowed = true) {
  const error = new ApiException({ code: 'UNAVAILABLE', message: '请求超时', retryable: true });
  const get = vi.spyOn(api, 'get').mockImplementation(async (path) => {
    if (path.startsWith('/summaries')) {
      if (readFails) throw error;
      return { summary: null };
    }
    if (path === '/ai/settings') return { cloudAllowed: allowed, provider: 'deepseek' };
    return path.startsWith('/journals') ? [{ aiAllowed: true }] : [];
  });
  const post = vi.spyOn(api, 'post').mockRejectedValue(error);
  const client = new QueryClient({ defaultOptions: { queries: { retry: false, gcTime: 0 } } });
  render(<QueryClientProvider client={client}><SummaryPage /></QueryClientProvider>);
  return { get, post };
}

it('读取失败后的重试只重读，不生成', async () => {
  const { get, post } = showSummary(true);
  fireEvent.click(await screen.findByRole('button', { name: '重试' }));
  await waitFor(() => expect(get.mock.calls.filter(([path]) => path.startsWith('/summaries'))).toHaveLength(2));
  expect(post).not.toHaveBeenCalled();
});

it('生成失败后明确点击重新生成才再次提交', async () => {
  const { post } = showSummary(false);
  fireEvent.click(await screen.findByRole('button', { name: '生成总结' }));
  fireEvent.click(await screen.findByRole('button', { name: '重新生成' }));
  await waitFor(() => expect(post).toHaveBeenCalledTimes(2));
});

it('云端关闭后保留说明，阻止生成', async () => {
  const { post } = showSummary(false, false);
  await screen.findByText(/云端 AI 已关闭/);
  const button = await screen.findByRole('button', { name: '生成总结' });
  expect((button as HTMLButtonElement).disabled).toBe(true);
  fireEvent.click(button);
  expect(post).not.toHaveBeenCalled();
});
