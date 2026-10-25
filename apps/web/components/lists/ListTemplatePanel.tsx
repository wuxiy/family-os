'use client';

import type { FamilyListTemplate } from '@family-os/types';
import { useQuery } from '@tanstack/react-query';
import { Bookmark, Plus, Trash2 } from 'lucide-react';
import { toast } from 'sonner';
import { listTypeLabel } from './list-copy';
import { deleteFamilyListTemplate, listFamilyListTemplates } from '@/lib/family-lists';
import { QueryState } from '@/components/ui/query-state';

// 手动模板选择器：挑选模板只是预填编辑器种子，创建仍走既有清单路径。
export function ListTemplatePanel({
  onClose,
  onPick,
  onTemplateChanged,
}: {
  onClose: () => void;
  onPick: (template: FamilyListTemplate) => void;
  onTemplateChanged: () => void;
}) {
  const {
    data: templates = [],
    isLoading,
    error,
    refetch,
  } = useQuery<FamilyListTemplate[]>({
    queryKey: ['family-list-templates'],
    queryFn: () => listFamilyListTemplates(),
  });

  async function removeTemplate(template: FamilyListTemplate) {
    try {
      await deleteFamilyListTemplate(template.id);
      toast.success('模板已删除');
      onTemplateChanged();
      await refetch();
    } catch {
      toast.error('模板删除失败');
    }
  }

  return (
    <section className="panel list-template-panel" aria-label="从模板新建清单">
      <div className="page-header">
        <div>
          <span className="section-label">手动模板</span>
          <h2 className="panel-title">从模板新建清单</h2>
          <p className="muted">模板只预填内容，创建前仍可逐项修改。</p>
        </div>
        <button className="button button-secondary" type="button" onClick={onClose}>
          关闭
        </button>
      </div>
      <QueryState
        isLoading={isLoading}
        error={error}
        isEmpty={templates.length === 0}
        empty="还没有模板。编辑一张清单时可以把它保存为模板。"
        errorTitle="模板加载失败"
        onRetry={() => refetch()}
      >
        <div className="list-template-grid">
          {templates.map((template) => (
            <article key={template.id} className="list-template-card">
              <div className="candidate-header">
                <div>
                  <div className="chip-row">
                    <span className="chip">{listTypeLabel(template.listType)}</span>
                    <span className="chip">{template.items.length} 项</span>
                  </div>
                </div>
                <div className="button-row">
                  <button
                    className="button button-danger icon-button"
                    type="button"
                    aria-label={`删除模板 ${template.title}`}
                    onClick={() => removeTemplate(template)}
                  >
                    <Trash2 size={16} />
                  </button>
                </div>
              </div>
              <h3 className="list-template-title">
                <Bookmark size={15} aria-hidden="true" />
                {template.title}
              </h3>
              {template.items.length > 0 ? (
                <ul className="list-template-items">
                  {template.items.slice(0, 6).map((item) => (
                    <li key={item}>{item}</li>
                  ))}
                  {template.items.length > 6 ? <li className="muted">…共 {template.items.length} 项</li> : null}
                </ul>
              ) : (
                <p className="muted">没有预置条目。</p>
              )}
              <button
                className="button button-soft"
                type="button"
                onClick={() => onPick(template)}
              >
                <Plus size={16} />
                用这个模板
              </button>
            </article>
          ))}
        </div>
      </QueryState>
    </section>
  );
}
