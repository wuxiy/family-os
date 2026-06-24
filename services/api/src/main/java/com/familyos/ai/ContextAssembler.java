package com.familyos.ai;

import com.familyos.family.Family;
import com.familyos.family.Member;
import com.familyos.journal.DailyJournal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ContextAssembler {
    private static final int RECENT_MAX_CHARS = 8000;
    private static final int TODAY_SUMMARY_MAX_CHARS = 12000;
    private static final int TODAY_MEMORY_MAX_CHARS = 8000;
    private static final int PER_JOURNAL_PREVIEW_CHARS = 200;

    public String assemble(
            Family family,
            List<Member> members,
            List<DailyJournal> todayJournals,
            List<DailyJournal> recentJournals,
            String promptVersion) {
        StringBuilder sb = new StringBuilder();
        Map<Long, String> memberNameById = memberNameIndex(members);

        sb.append(safetyBoundaries()).append("\n\n");
        sb.append("# 家庭档案\n");
        sb.append("家庭：").append(family.name()).append("\n");
        sb.append("时区：").append(family.timezone()).append("\n");
        sb.append("成员：\n");
        for (Member member : members) {
            sb.append("- ").append(member.displayName()).append("（").append(member.role()).append("）");
            if (member.notes() != null && !member.notes().isBlank()) {
                sb.append("：").append(member.notes());
            }
            sb.append("\n");
        }

        List<DailyJournal> summaryEligible = todayJournals.stream()
                .filter(DailyJournal::aiAllowed)
                .toList();
        sb.append("\n# summaryEligibleJournals\n");
        if (summaryEligible.isEmpty()) {
            sb.append("（今天没有允许 AI 分析的记录）\n");
        }
        appendWithBudget(sb, newestFirst(summaryEligible), TODAY_SUMMARY_MAX_CHARS, false, memberNameById);

        List<DailyJournal> memoryEligible = summaryEligible.stream()
                .filter(DailyJournal::memoryCandidateAllowed)
                .toList();
        sb.append("\n# memoryEligibleJournals\n");
        sb.append("以下记录允许生成 memoryCandidates。memoryCandidates 必须只引用这里的 journal id，并返回 sourceJournalIds。\n");
        if (memoryEligible.isEmpty()) {
            sb.append("（今天没有允许沉淀为长期记忆的记录）\n");
        }
        appendWithBudget(sb, newestFirst(memoryEligible), TODAY_MEMORY_MAX_CHARS, false, memberNameById);

        sb.append("\n# recentJournals\n");
        appendWithBudget(
                sb,
                newestFirst(recentJournals.stream().filter(DailyJournal::aiAllowed).toList()),
                RECENT_MAX_CHARS,
                true,
                memberNameById);

        sb.append("\n# promptVersion\n").append(promptVersion).append("\n");
        return sb.toString();
    }

    private void appendWithBudget(
            StringBuilder sb,
            List<DailyJournal> journals,
            int maxChars,
            boolean preview,
            Map<Long, String> memberNameById) {
        int remaining = maxChars;
        for (DailyJournal journal : journals) {
            String line = journalLine(journal, preview, memberNameById);
            if (line.length() > remaining) {
                if (remaining > 500) {
                    sb.append(line, 0, Math.min(line.length(), remaining)).append("...\n");
                }
                break;
            }
            sb.append(line).append("\n");
            remaining -= line.length();
        }
    }

    private String journalLine(DailyJournal journal, boolean preview, Map<Long, String> memberNameById) {
        StringBuilder line = new StringBuilder();
        line.append("- journalId ").append(journal.id())
                .append("  日期 ").append(journal.journalDate())
                .append("  情绪 ").append(journal.mood() == null ? "未记录" : journal.mood())
                .append("  标签 ").append(journal.tags());
        if (journal.authorMemberId() != null) {
            line.append("  记录人 ").append(memberName(journal.authorMemberId(), memberNameById));
        }
        if (!journal.involvedMemberIds().isEmpty()) {
            line.append("  涉及成员 ").append(memberNames(journal.involvedMemberIds(), memberNameById));
        }
        if ("sensitive".equals(journal.sensitivityLevel())) {
            line.append("  [敏感]");
        }
        if (journal.hasConflict()) {
            line.append("  [有冲突]");
        }
        if (!journal.memoryCandidateAllowed()) {
            line.append("  [不提取记忆候选]");
        }
        line.append("\n  内容：").append(content(journal.content(), preview));
        if (journal.memorableMoment() != null && !journal.memorableMoment().isBlank()) {
            line.append("\n  值得保存：").append(journal.memorableMoment());
        }
        if (journal.tomorrowAttention() != null && !journal.tomorrowAttention().isBlank()) {
            line.append("\n  明天注意：").append(journal.tomorrowAttention());
        }
        return line.toString();
    }

    private List<DailyJournal> newestFirst(List<DailyJournal> journals) {
        return journals.stream()
                .sorted(Comparator.comparing(DailyJournal::journalDate).reversed()
                        .thenComparing(Comparator.comparing(DailyJournal::createdAt).reversed())
                        .thenComparing(Comparator.comparing(DailyJournal::id, Comparator.nullsLast(Long::compareTo)).reversed()))
                .toList();
    }

    private Map<Long, String> memberNameIndex(List<Member> members) {
        Map<Long, String> names = new LinkedHashMap<>();
        for (Member member : members) {
            if (member.id() != null) {
                names.put(member.id(), member.displayName());
            }
        }
        return names;
    }

    private String memberNames(List<Long> ids, Map<Long, String> memberNameById) {
        return ids.stream()
                .map(id -> memberName(id, memberNameById))
                .toList()
                .toString();
    }

    private String memberName(Long id, Map<Long, String> memberNameById) {
        String name = memberNameById.get(id);
        return name == null || name.isBlank() ? "#" + id : name;
    }

    private String content(String value, boolean preview) {
        if (value == null) {
            return "";
        }
        if (preview && value.length() > PER_JOURNAL_PREVIEW_CHARS) {
            return value.substring(0, PER_JOURNAL_PREVIEW_CHARS) + "...";
        }
        return value;
    }

    private String safetyBoundaries() {
        return """
                # 安全边界（严格遵守）
                1. 不做医疗诊断 / 心理诊断 / 对错判断
                2. 不鼓励控制、监视、操纵家庭成员
                3. 儿童 / 老人 / 高压冲突：只提醒 + 建议专业求助，不下结论
                4. high 风险只能建议关注或就医，不解释症状
                5. 输出必须符合给定 JSON schema，不得加自然语言前言
                """;
    }
}
