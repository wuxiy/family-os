import { useState } from 'react';
import { Textarea, Text, View } from '@tarojs/components';
import './FeedbackSheet.scss';

export type FeedbackAction = 'complete' | 'skip';

/**
 * 任务完成/跳过的轻量反馈 sheet：feedbackScore 1..5 必填
 * （既有契约 TaskFeedbackRequest），feedbackNote 可选（FLOW-08）。
 * 完成（主按钮）与跳过（secondaryLabel，CEND-UI-011：跳过不在
 * 列表行常驻，只出现在反馈流内）共用同一份评分输入。
 */
export default function FeedbackSheet({
  title,
  taskTitle,
  primaryLabel,
  secondaryLabel,
  submitting,
  onSubmit,
  onCancel,
}: {
  title: string;
  taskTitle: string;
  /** 主动作文案（完成任务）。 */
  primaryLabel: string;
  /** 次动作文案（跳过任务）；缺省时不渲染该按钮。 */
  secondaryLabel?: string;
  submitting: boolean;
  onSubmit: (feedback: { feedbackScore: number; feedbackNote: string | null }, action: FeedbackAction) => void;
  onCancel: () => void;
}) {
  const [score, setScore] = useState<number | null>(null);
  const [note, setNote] = useState('');

  const submit = (action: FeedbackAction) => {
    if (score === null || submitting) {
      return;
    }
    const trimmed = note.trim();
    onSubmit({ feedbackScore: score, feedbackNote: trimmed === '' ? null : trimmed }, action);
  };

  const disabled = score === null || submitting;

  return (
    <View className="sheet-mask" catchMove onClick={onCancel}>
      <View className="sheet" aria-role="dialog" aria-modal={true} onClick={(event) => event.stopPropagation()}>
        <Text className="sheet__title">{title}</Text>
        <Text className="sheet__task">{taskTitle}</Text>
        <View className="feedback-sheet__label">
          这次行动有多大帮助？<Text className="feedback-sheet__required">必填</Text>
        </View>
        <View className="score-row" aria-role="radiogroup">
          {[1, 2, 3, 4, 5].map((value) => (
            <Text
              key={value}
              className="score-option"
              data-active={score === value}
              aria-role="radio"
              aria-checked={score === value}
              aria-label={`${value} 分`}
              onClick={() => setScore(value)}
            >
              {value}
            </Text>
          ))}
        </View>
        <Textarea
          className="feedback-sheet__note"
          placeholder="补充说明（可选）"
          aria-label="补充说明（可选）"
          value={note}
          maxlength={200}
          onInput={(event) => setNote(event.detail.value)}
        />
        <View className="feedback-sheet__actions">
          {secondaryLabel !== undefined && (
            <Text
              className={`button button--secondary feedback-sheet__action${disabled ? ' button--disabled' : ''}`}
              aria-role="button"
              aria-disabled={disabled}
              onClick={() => submit('skip')}
            >
              {secondaryLabel}
            </Text>
          )}
          <Text
            className={`button button--primary feedback-sheet__action${disabled ? ' button--disabled' : ''}`}
            aria-role="button"
            aria-disabled={disabled}
            onClick={() => submit('complete')}
          >
            {submitting ? '提交中' : primaryLabel}
          </Text>
        </View>
        <Text className="text-link text-link--center feedback-sheet__cancel" aria-role="button" onClick={onCancel}>
          取消
        </Text>
      </View>
    </View>
  );
}
