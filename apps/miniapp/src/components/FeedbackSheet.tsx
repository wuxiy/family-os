import { useState } from 'react';
import { Textarea, Text, View } from '@tarojs/components';
import './FeedbackSheet.scss';

/**
 * 任务完成/跳过的轻量反馈 sheet：feedbackScore 1..5 必填
 * （既有契约 TaskFeedbackRequest），feedbackNote 可选（FLOW-08）。
 */
export default function FeedbackSheet({
  title,
  taskTitle,
  submitLabel,
  submitting,
  onSubmit,
  onCancel,
}: {
  title: string;
  taskTitle: string;
  submitLabel: string;
  submitting: boolean;
  onSubmit: (feedback: { feedbackScore: number; feedbackNote: string | null }) => void;
  onCancel: () => void;
}) {
  const [score, setScore] = useState<number | null>(null);
  const [note, setNote] = useState('');

  const confirm = () => {
    if (score === null || submitting) {
      return;
    }
    const trimmed = note.trim();
    onSubmit({ feedbackScore: score, feedbackNote: trimmed === '' ? null : trimmed });
  };

  return (
    <View className="sheet-mask" catchMove onClick={onCancel}>
      <View className="sheet" onClick={(event) => event.stopPropagation()}>
        <Text className="sheet__title">{title}</Text>
        <Text className="sheet__task">{taskTitle}</Text>
        <View className="feedback-sheet__label">
          这次行动有多大帮助？<Text className="feedback-sheet__required">必填</Text>
        </View>
        <View className="score-row">
          {[1, 2, 3, 4, 5].map((value) => (
            <Text
              key={value}
              className="score-option"
              data-active={score === value}
              onClick={() => setScore(value)}
            >
              {value}
            </Text>
          ))}
        </View>
        <Textarea
          className="feedback-sheet__note"
          placeholder="补充说明（可选）"
          value={note}
          maxlength={200}
          onInput={(event) => setNote(event.detail.value)}
        />
        <View className="feedback-sheet__actions">
          <Text className="button button--secondary feedback-sheet__action" onClick={onCancel}>
            取消
          </Text>
          <Text
            className={`button button--primary feedback-sheet__action${score === null || submitting ? ' button--disabled' : ''}`}
            onClick={confirm}
          >
            {submitting ? '提交中' : submitLabel}
          </Text>
        </View>
      </View>
    </View>
  );
}
