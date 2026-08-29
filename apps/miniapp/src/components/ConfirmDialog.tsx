import { Text, View } from '@tarojs/components';

/**
 * 二次确认弹层：删除记录（FLOW-05）、敏感候选确认（FLOW-09）、
 * 取消不触发任何写操作。
 */
export default function ConfirmDialog({
  title,
  body,
  confirmLabel,
  danger,
  submitting,
  onConfirm,
  onCancel,
}: {
  title: string;
  body: string;
  confirmLabel: string;
  danger?: boolean;
  submitting?: boolean;
  onConfirm: () => void;
  onCancel: () => void;
}) {
  return (
    <View className="modal-mask" catchMove onClick={onCancel}>
      <View className="modal" aria-role="alertdialog" aria-modal={true} onClick={(event) => event.stopPropagation()}>
        <Text className="modal__title">{title}</Text>
        <Text className="modal__body">{body}</Text>
        <View className="modal__actions">
          <Text className="button button--secondary" aria-role="button" onClick={onCancel}>
            取消
          </Text>
          <Text
            className={`button ${danger === true ? 'button--danger' : 'button--primary'}${submitting === true ? ' button--disabled' : ''}`}
            aria-role="button"
            aria-disabled={submitting === true}
            onClick={submitting === true ? undefined : onConfirm}
          >
            {submitting === true ? '处理中' : confirmLabel}
          </Text>
        </View>
      </View>
    </View>
  );
}
