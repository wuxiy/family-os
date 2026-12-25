'use client';

import type { Family, WeeklyReportSummary, WeeklyReportView } from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CalendarRange, ChevronLeft, ChevronRight, Sparkles, Trash2 } from 'lucide-react';
import { useState } from 'react';
import { toast } from 'sonner';
import { CloudPermission, useCloudPermission } from '@/components/ui/CloudPermission';
import { QueryState } from '@/components/ui/query-state';
import { ApiException, api } from '@/lib/api-client';
import { todayIsoInZone } from '@/lib/date';

function mondayOf(isoDate: string) {
  const date = new Date(`${isoDate}T00:00:00Z`);
  const offset = (date.getUTCDay() + 6) % 7;
  date.setUTCDate(date.getUTCDate() - offset);
  return date.toISOString().slice(0, 10);
}

function shiftWeek(weekStart: string, weeks: number) {
  const date = new Date(`${weekStart}T00:00:00Z`);
  date.setUTCDate(date.getUTCDate() + weeks * 7);
  return date.toISOString().slice(0, 10);
}

function weekLabel(weekStart: string) {
  const end = new Date(`${weekStart}T00:00:00Z`);
  end.setUTCDate(end.getUTCDate() + 6);
  return `${weekStart} ~ ${end.toISOString().slice(0, 10)}`;
}

export default function ReportPage() {
  const permission = useCloudPermission();
  const queryClient = useQueryClient();
  const { data: family } = useQuery<Family>({ queryKey: ['family'], queryFn: () => api.get('/families/me') });
  const currentWeek = mondayOf(todayIsoInZone(family?.timezone));
  const [week, setWeek] = useState(currentWeek);

  const reportQuery = useQuery<WeeklyReportView>({
    queryKey: ['weekly-report', week],
    queryFn: () => api.get(`/reports/weekly?week=${week}`),
  });
  const historyQuery = useQuery<WeeklyReportSummary[]>({
    queryKey: ['weekly-report-list'],
    queryFn: () => api.get('/reports/weekly/list'),
  });

  const generate = useMutation({
    mutationFn: () => api.post<WeeklyReportView>('/reports/weekly/generate', { weekStart: week }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['weekly-report'] });
      queryClient.invalidateQueries({ queryKey: ['weekly-report-list'] });
      toast.success('周报已生成');
    },
    onError: (error) =>
      toast.error(error instanceof ApiException ? error.error.message : '生成周报失败'),
  });

  const remove = useMutation({
    mutationFn: () => api.del<void>(`/reports/weekly?week=${week}`),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['weekly-report'] });
      queryClient.invalidateQueries({ queryKey: ['weekly-report-list'] });
      toast.success('周报已删除');
    },
    onError: (error) =>
      toast.error(error instanceof ApiException ? error.error.message : '删除失败'),
  });

  const report = reportQuery.data?.report ?? null;

  return (
    <div className="page-stack report-page">
      <header className="page-header">
        <div>
          <h1 className="page-title">家庭周报</h1>
          <p className="muted">每周手动生成：本地统计 + 云许可下的 AI 叙事。</p>
        </div>
        <div className="button-row">
          <button
            className="button button-secondary"
            type="button"
            aria-label="上一周"
            onClick={() => setWeek(shiftWeek(week, -1))}
          >
            <ChevronLeft size={17} />
          </button>
          <button
            className="button button-secondary"
            type="button"
            aria-label="下一周"
            disabled={week >= currentWeek}
            onClick={() => setWeek(shiftWeek(week, 1))}
          >
            <ChevronRight size={17} />
          </button>
        </div>
      </header>

      <section className="panel form-grid">
        <CloudPermission permission={permission} />
        <div className="toggle-row report-actions">
          <span>
            <strong>{weekLabel(week)}</strong>
            <br />
            <small className="muted">{week === currentWeek ? '本周' : '历史周'}</small>
          </span>
          <button
            className="button button-primary"
            type="button"
            disabled={generate.isPending}
            onClick={() => generate.mutate()}
          >
            <Sparkles size={17} />
            {generate.isPending ? '生成中' : report ? '重新生成' : '生成周报'}
          </button>
        </div>

        <QueryState
          isLoading={reportQuery.isLoading}
          error={reportQuery.error}
          isEmpty={report == null}
          empty="这一周还没有生成周报。"
          errorTitle="周报加载失败"
          onRetry={() => reportQuery.refetch()}
        >
          {report ? (
            <div className="form-grid">
              <dl className="report-stats" aria-label="本周家庭统计">
                <div><dt>记录天数</dt><dd>{report.stats.journalDays}<small>天</small></dd></div>
                <div><dt>家庭记录</dt><dd>{report.stats.journalEntries}<small>条</small></dd></div>
                <div><dt>完成任务</dt><dd>{report.stats.tasksCompleted}</dd></div>
                <div><dt>跳过任务</dt><dd>{report.stats.tasksSkipped}</dd></div>
                <div><dt>新增记忆</dt><dd>{report.stats.memoriesConfirmed}</dd></div>
                <div><dt>儿童复盘</dt><dd>{report.stats.childRuleReviews}</dd></div>
              </dl>

              {report.narrative ? (
                <div className="form-grid">
                  <p>{report.narrative.summary}</p>
                  {report.narrative.highlights.length > 0 ? (
                    <div>
                      <span className="section-label">本周亮点</span>
                      <ul>
                        {report.narrative.highlights.map((item) => (
                          <li key={item}>{item}</li>
                        ))}
                      </ul>
                    </div>
                  ) : null}
                  {report.narrative.attentionPoints.length > 0 ? (
                    <div>
                      <span className="section-label">值得关注</span>
                      <ul>
                        {report.narrative.attentionPoints.map((item) => (
                          <li key={item}>{item}</li>
                        ))}
                      </ul>
                    </div>
                  ) : null}
                  {report.narrative.nextWeekSuggestions.length > 0 ? (
                    <div>
                      <span className="section-label">下周建议</span>
                      <ul>
                        {report.narrative.nextWeekSuggestions.map((item) => (
                          <li key={item}>{item}</li>
                        ))}
                      </ul>
                    </div>
                  ) : null}
                  <p className="muted">
                    {report.modelProvider} · {report.modelName} · {report.promptVersion}
                  </p>
                </div>
              ) : (
                <p className="muted">本周报仅包含本地统计，没有 AI 叙述。</p>
              )}

              <div className="button-row">
                <button
                  className="button button-danger"
                  type="button"
                  disabled={remove.isPending}
                  onClick={() =>
                    toast('确认删除这一周的周报？', {
                      action: { label: '删除', onClick: () => remove.mutate() },
                    })
                  }
                >
                  <Trash2 size={16} />
                  删除本周报
                </button>
              </div>
            </div>
          ) : null}
        </QueryState>
      </section>

      <section className="panel form-grid">
        <h2 className="panel-title">
          <CalendarRange size={17} /> 历史周报
        </h2>
        <QueryState
          isLoading={historyQuery.isLoading}
          error={historyQuery.error}
          isEmpty={(historyQuery.data ?? []).length === 0}
          empty="还没有历史周报。"
          errorTitle="历史周报加载失败"
          onRetry={() => historyQuery.refetch()}
        >
          <div className="candidate-list">
            {(historyQuery.data ?? []).map((item) => (
              <button
                key={item.weekStart}
                className={`chip ${item.weekStart === week ? 'selected' : ''}`.trim()}
                type="button"
                onClick={() => setWeek(item.weekStart)}
              >
                {item.weekStart}
                {item.hasNarrative ? '' : ' · 仅统计'}
              </button>
            ))}
          </div>
        </QueryState>
      </section>
    </div>
  );
}
