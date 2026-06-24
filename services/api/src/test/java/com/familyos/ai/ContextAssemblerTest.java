package com.familyos.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.familyos.family.Family;
import com.familyos.family.Member;
import com.familyos.journal.DailyJournal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ContextAssemblerTest {
    private final ContextAssembler assembler = new ContextAssembler();

    @Test
    void excludesAiDisallowedJournals() {
        Family family = family();
        DailyJournal ok = journal(1L, "孩子笑了", true, "normal", true);
        DailyJournal blocked = journal(2L, "夫妻冲突私密内容", false, "private", true);

        String context = assembler.assemble(family, List.of(), List.of(ok, blocked), List.of(), "v1");

        assertThat(context).contains("孩子笑了");
        assertThat(context).doesNotContain("夫妻冲突私密内容");
    }

    @Test
    void marksSensitiveButAllowedJournals() {
        DailyJournal sensitive = journal(1L, "奶奶健康敏感记录", true, "sensitive", true);

        String context = assembler.assemble(family(), List.of(), List.of(sensitive), List.of(), "v1");

        assertThat(context).contains("奶奶健康敏感记录");
        assertThat(context).contains("[敏感]");
    }

    @Test
    void memoryDisallowedJournalOnlyAppearsInSummaryEligibleSection() {
        DailyJournal noMemory = journal(1L, "只允许总结不允许记忆", true, "normal", false);

        String context = assembler.assemble(family(), List.of(), List.of(noMemory), List.of(), "v1");

        assertThat(context).contains("# summaryEligibleJournals").contains("只允许总结不允许记忆");
        assertThat(context.substring(context.indexOf("# memoryEligibleJournals")))
                .doesNotContain("只允许总结不允许记忆");
    }

    @Test
    void includesAuthorAndInvolvedMemberNamesInJournalLines() {
        DailyJournal journal = new DailyJournal(1L, 1L, 10L, LocalDate.of(2026, 6, 19), "一起读绘本",
                List.of(11L, 12L), List.of("育儿"), "happy", false, null, null,
                "normal", true, true, Instant.now(), Instant.now());
        List<Member> members = List.of(
                member(10L, "爸爸", "father"),
                member(11L, "孩子", "child"),
                member(12L, "妈妈", "mother"));

        String context = assembler.assemble(family(), members, List.of(journal), List.of(), "v1");

        assertThat(context)
                .contains("记录人 爸爸")
                .contains("涉及成员 [孩子, 妈妈]");
    }

    @Test
    void todayBudgetKeepsNewestJournalsWhenOlderRecordExceedsBudget() {
        DailyJournal olderHuge = journal(
                1L,
                "旧记录：" + "很长".repeat(7000),
                true,
                "normal",
                true,
                Instant.parse("2026-06-19T08:00:00Z"));
        DailyJournal newest = journal(
                2L,
                "最新短记录必须保留",
                true,
                "normal",
                true,
                Instant.parse("2026-06-19T09:00:00Z"));

        String context = assembler.assemble(family(), List.of(), List.of(olderHuge, newest), List.of(), "v1");
        String summarySection = context.substring(
                context.indexOf("# summaryEligibleJournals"),
                context.indexOf("# memoryEligibleJournals"));
        String memorySection = context.substring(
                context.indexOf("# memoryEligibleJournals"),
                context.indexOf("# recentJournals"));

        assertThat(summarySection).contains("最新短记录必须保留");
        assertThat(memorySection).contains("最新短记录必须保留");
    }

    private Family family() {
        return new Family(1L, "我家", "Asia/Shanghai", Instant.now(), Instant.now());
    }

    private DailyJournal journal(Long id, String content, boolean aiAllowed, String sensitivity, boolean memAllowed) {
        return journal(id, content, aiAllowed, sensitivity, memAllowed, Instant.now());
    }

    private DailyJournal journal(
            Long id,
            String content,
            boolean aiAllowed,
            String sensitivity,
            boolean memAllowed,
            Instant createdAt) {
        return new DailyJournal(id, 1L, 1L, LocalDate.of(2026, 6, 19), content,
                List.of(), List.of("育儿"), "happy", false, null, null,
                sensitivity, aiAllowed, memAllowed, createdAt, createdAt);
    }

    private Member member(Long id, String displayName, String role) {
        return new Member(id, 1L, displayName, role, null, null, Instant.now(), Instant.now());
    }
}
