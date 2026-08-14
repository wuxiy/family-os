package com.familyos.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.familyos.family.FamilyRepository;
import com.familyos.family.MemberRepository;
import com.familyos.journal.AiSuggestion;
import com.familyos.journal.JournalRequest;
import com.familyos.journal.JournalService;
import com.familyos.journal.SuggestionRepository;
import com.familyos.memory.CandidateRepository;
import com.familyos.memory.MemoryCandidate;
import com.familyos.memory.MemoryService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "DATABASE_URL=jdbc:tc:postgresql:17-alpine:///familyos",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
        "familyos.owner-password=test-secret"
})
class FamilyCoachServiceTest {
    @Autowired
    FamilyRepository families;

    @Autowired
    MemberRepository members;

    @Autowired
    JournalService journals;

    @Autowired
    AiSummaryRepository summaries;

    @Autowired
    SuggestionRepository suggestions;

    @Autowired
    CandidateRepository candidates;

    @Autowired
    MemoryService memoryService;

    @Autowired
    ContextAssembler assembler;

    @Autowired
    PromptLoader promptLoader;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void generateSummaryPersistsLoopAndPreservesHandledRowsOnRegeneration() {
        Long familyId = families.single().id();
        LocalDate today = LocalDate.of(2026, 6, 19);
        var memoryEligible = journals.create(familyId, new JournalRequest(today, null, "孩子今天第一次主动说谢谢",
                List.of(), List.of("育儿", "记忆"), "happy", false, "晚饭时主动说谢谢", null,
                "normal", true, true));
        var memoryBlocked = journals.create(familyId, new JournalRequest(today, null, "只允许总结，不允许沉淀为长期记忆",
                List.of(), List.of("伴侣"), "relaxed", false, null, null,
                "private", true, false));

        AtomicReference<String> response = new AtomicReference<>(modelResponse(memoryEligible.id(), memoryBlocked.id()));
        FamilyCoachService coach = new FamilyCoachService(families, members, journals, summaries, suggestions,
                candidates, assembler, promptLoader, "deepseek-chat",
                AiStructuredCall.forTesting(() -> true, promptLoader, false, true, ignored -> response.get()),
                AiWriteBoundary.direct(), Clock.systemUTC());

        SummaryResult first = coach.generateSummary(familyId, today);

        assertThat(first.summary().stale()).isFalse();
        assertThat(suggestions.findBySourceSummaryId(first.summary().id())).hasSize(1);
        assertThat(first.candidates()).hasSize(1);
        assertThat(first.candidates().getFirst().sourceJournalIds()).containsExactly(memoryEligible.id());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM memory_candidates WHERE source_summary_id = ?",
                Long.class, first.summary().id())).isEqualTo(1L);

        MemoryCandidate confirmed = first.candidates().getFirst();
        memoryService.confirm(confirmed.id());
        AiSuggestion withFeedback = first.suggestion();
        suggestions.save(new AiSuggestion(withFeedback.id(), withFeedback.familyId(), withFeedback.sourceSummaryId(),
                withFeedback.forDate(), withFeedback.title(), withFeedback.reason(), withFeedback.steps(),
                withFeedback.suggestedWords(), "done", 5, "今天照做了，效果不错",
                withFeedback.createdAt(), Instant.now()));

        SummaryResult second = coach.generateSummary(familyId, today);

        assertThat(second.summary().id()).isEqualTo(first.summary().id());
        assertThat(candidates.findBySourceSummaryIdAndStatus(first.summary().id(), "confirmed"))
                .extracting(MemoryCandidate::id)
                .contains(confirmed.id());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM family_memories WHERE source_candidate_id = ?",
                Long.class, confirmed.id())).isEqualTo(1L);
        assertThat(suggestions.findBySourceSummaryId(first.summary().id()))
                .extracting(AiSuggestion::feedbackNote)
                .contains("今天照做了，效果不错");
        assertThat(suggestions.findBySourceSummaryId(first.summary().id()))
                .filteredOn(s -> "pending".equals(s.status()))
                .hasSize(1);
    }

    private String modelResponse(Long allowedJournalId, Long blockedJournalId) {
        return """
                {
                  "summary": "今天整体平稳，孩子表达有一个值得肯定的进步。",
                  "positiveSignals": ["孩子主动表达感谢"],
                  "attentionPoints": ["继续保持轻量鼓励"],
                  "tomorrowAction": {
                    "title": "继续捕捉一次正向表达",
                    "reason": "及时回应能帮助孩子巩固表达意愿",
                    "steps": ["观察一次孩子主动表达", "用一句具体的话回应"],
                    "suggestedWords": "谢谢你告诉我，我听见了。"
                  },
                  "memoryCandidates": [
                    {
                      "title": "孩子第一次主动说谢谢",
                      "content": "晚饭时，孩子第一次主动对家人说谢谢。",
                      "reason": "这是语言和关系表达上的成长节点。",
                      "sensitivity": "normal",
                      "sourceJournalIds": [%d]
                    },
                    {
                      "title": "不应保存的私密记录",
                      "content": "这条引用了不允许记忆化的记录。",
                      "reason": "用于验证过滤。",
                      "sensitivity": "private",
                      "sourceJournalIds": [%d]
                    }
                  ],
                  "riskFlags": []
                }
                """.formatted(allowedJournalId, blockedJournalId);
    }
}
