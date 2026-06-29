import type { AiSuggestion, FeedbackRequest } from '@family-os/types';
import { MessageSquareQuote } from 'lucide-react';
import { FeedbackControl } from './FeedbackControl';

export function TomorrowActionCard({
  suggestion,
  onFeedbackSave,
}: {
  suggestion: AiSuggestion;
  onFeedbackSave: (suggestion: AiSuggestion, request: FeedbackRequest) => Promise<AiSuggestion>;
}) {
  const steps = suggestion.steps ?? [];

  return (
    <section className="panel action-panel">
      <span className="section-label">明日一个行动</span>
      <h2 className="action-title">{suggestion.title}</h2>
      {suggestion.reason ? <p className="muted">{suggestion.reason}</p> : null}
      {steps.length > 0 ? (
        <ul className="list">
          {steps.map((step, index) => (
            <li key={`${step}-${index}`}>{step}</li>
          ))}
        </ul>
      ) : null}
      {suggestion.suggestedWords ? (
        <div className="quote">
          <MessageSquareQuote size={16} />
          <span>「{suggestion.suggestedWords}」</span>
        </div>
      ) : null}
      <FeedbackControl suggestion={suggestion} onSave={(request) => onFeedbackSave(suggestion, request)} />
    </section>
  );
}
