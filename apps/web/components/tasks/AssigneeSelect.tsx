'use client';

import type { FamilyMember } from '@family-os/types';
import Link from 'next/link';

export function AssigneeSelect({
  members,
  value,
  disabled,
  onChange,
}: {
  members: FamilyMember[];
  value: string;
  disabled?: boolean;
  onChange: (value: string) => void;
}) {
  const hasMembers = members.length > 0;

  return (
    <label className="field">
      <span>负责人</span>
      <select
        className="select"
        value={value}
        onChange={(event) => onChange(event.target.value)}
        disabled={disabled || !hasMembers}
      >
        <option value="">{hasMembers ? '不指定' : '还没有家庭成员'}</option>
        {members.map((member) => (
          <option key={member.id} value={member.id}>
            {member.displayName}
          </option>
        ))}
      </select>
      {!hasMembers ? (
        <Link className="field-hint field-link" href="/settings">
          去设置添加家庭成员
        </Link>
      ) : null}
    </label>
  );
}
