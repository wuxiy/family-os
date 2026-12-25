import type { AiSuggestion, FamilyTask, FeedbackRequest } from '@family-os/types';
import { CheckCircle2, MessageSquareQuote } from 'lucide-react';
import Link from 'next/link';
import { FeedbackControl } from './FeedbackControl';

export function TomorrowActionCard({
  suggestion,
  today,
  sourceTask,
  onFeedbackSave,
}: {
  suggestion: AiSuggestion;
  today: string;
  sourceTask?: FamilyTask | null;
  onFeedbackSave: (suggestion: AiSuggestion, request: FeedbackRequest) => Promise<AiSuggestion>;
}) {
  const steps = suggestion.steps ?? [];

  return (
    <section className="panel action-panel">
      <span className="section-label">{suggestion.forDate === today ? '今日行动' : `${suggestion.forDate} 行动`}</span>
      <h2 className="action-title">{suggestion.title}</h2>
      {suggestion.reason ? <p className="muted">{suggestion.reason}</p> : null}
      {steps.length > 0 ? (
        <ol className="action-steps">
          {steps.map((step, index) => (
            <li key={`${step}-${index}`}>{step}</li>
          ))}
        </ol>
      ) : null}
      {suggestion.suggestedWords ? (
        <div className="quote">
          <MessageSquareQuote size={16} />
          <span>「{suggestion.suggestedWords}」</span>
        </div>
      ) : null}
      {sourceTask ? (
        <div className="notice success">
          <CheckCircle2 size={17} />
          <span>已转为任务：{sourceTask.title}</span>
          <Link className="button button-secondary" href="/tasks">
            查看任务
          </Link>
        </div>
      ) : (
        <FeedbackControl suggestion={suggestion} onSave={(request) => onFeedbackSave(suggestion, request)} />
      )}
    </section>
  );
}
