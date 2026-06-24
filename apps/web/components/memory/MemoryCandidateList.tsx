import type { MemoryCandidate } from '@family-os/types';
import { MemoryCandidateItem } from './MemoryCandidateItem';

type ConfirmPayload = { id: number; request?: { confirmSensitive?: boolean } };

export function MemoryCandidateList({
  candidates,
  disabled,
  onConfirm,
  onReject,
  onEdit,
}: {
  candidates: MemoryCandidate[];
  disabled?: boolean;
  onConfirm: (payload: ConfirmPayload) => void;
  onReject: (id: number) => void;
  onEdit: (payload: { id: number; title: string; content: string }) => void;
}) {
  if (candidates.length === 0) {
    return <section className="panel state-box">没有待确认的记忆候选。</section>;
  }

  return (
    <div className="candidate-list">
      {candidates.map((candidate) => (
        <MemoryCandidateItem
          key={candidate.id}
          candidate={candidate}
          disabled={disabled}
          onConfirm={onConfirm}
          onReject={onReject}
          onEdit={onEdit}
        />
      ))}
    </div>
  );
}
