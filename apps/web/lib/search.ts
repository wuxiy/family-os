import type { SearchItem, SearchItemType, SearchResponse } from '@family-os/types';
import { api } from './api-client';

export function searchFamily(
  params: { q: string; types?: SearchItemType[]; signal?: AbortSignal },
) {
  const search = new URLSearchParams({ q: params.q });
  if (params.types?.length) {
    search.set('types', params.types.join(','));
  }
  return api
    .get<SearchResponse>(`/search?${search.toString()}`, params.signal)
    .then((response) => response.items);
}

export function searchItemHref(item: SearchItem): string {
  switch (item.type) {
    case 'task':
      return '/tasks';
    case 'list':
      return '/tasks?view=lists';
    case 'trip':
      return '/tasks?view=trips';
    case 'memory':
      return '/memory';
    case 'journal':
      return item.date ? `/journal?date=${item.date}` : '/journal';
  }
}

export function searchItemTypeLabel(type: SearchItemType): string {
  switch (type) {
    case 'task':
      return '任务';
    case 'list':
      return '清单';
    case 'trip':
      return '旅行';
    case 'memory':
      return '记忆';
    case 'journal':
      return '记录';
  }
}
