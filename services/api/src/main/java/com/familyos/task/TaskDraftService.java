package com.familyos.task;

import com.familyos.ai.AiCallRequest;
import com.familyos.ai.AiStructuredCall;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.journal.AiSuggestion;
import com.familyos.journal.DailyJournal;
import com.familyos.journal.JournalService;
import com.familyos.journal.SuggestionRepository;
import com.familyos.memory.MemoryRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class TaskDraftService {
    private static final int INPUT_MAX_LENGTH = 1000;
    private static final int TITLE_MAX_LENGTH = 120;
    private static final int DESCRIPTION_MAX_LENGTH = 2000;
    private static final int CONTEXT_ITEM_MAX_LENGTH = 300;
    private static final int CLARIFICATION_MAX_LENGTH = 240;
    private static final Set<String> SENSITIVITIES = Set.of("normal", "private", "sensitive");
    private static final ObjectMapper JSON = new ObjectMapper();

    private final FamilyRepository families;
    private final MemberRepository members;
    private final JournalService journals;
    private final MemoryRepository memories;
    private final SuggestionRepository suggestions;
    private final TaskRepository tasks;
    private final AiStructuredCall ai;
    private final Clock clock;

    public TaskDraftService(
            FamilyRepository families,
            MemberRepository members,
            JournalService journals,
            MemoryRepository memories,
            SuggestionRepository suggestions,
            TaskRepository tasks,
            AiStructuredCall ai,
            Clock clock) {
        this.families = families;
        this.members = members;
        this.journals = journals;
        this.memories = memories;
        this.suggestions = suggestions;
        this.tasks = tasks;
        this.ai = ai;
        this.clock = clock;
    }

    public TaskDraft fromSuggestion(Long familyId, Long suggestionId) {
        Family family = requireFamily(familyId);
        AiSuggestion suggestion = suggestions.findById(suggestionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "来源建议不存在"));
        if (!familyId.equals(suggestion.familyId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "来源建议不存在");
        }
        tasks.findByFamilyIdAndSource(familyId, "ai_suggestion", suggestionId)
                .ifPresent(task -> {
                    throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这条建议已转为任务");
                });
        return new TaskDraft(
                requiredText(suggestion.title(), "建议标题不能为空", TITLE_MAX_LENGTH),
                suggestionDescription(suggestion),
                familyToday(family),
                null,
                null,
                "normal",
                "ai_suggestion",
                suggestionId,
                1.0,
                null);
    }

    public TaskDraft fromInbox(Long familyId, TaskDraftRequest req) {
        Family family = requireFamily(familyId);
        String input = requiredText(req == null ? null : req.input(), "请输入要交代的家庭事务", INPUT_MAX_LENGTH);
        LocalDate today = familyToday(family);
        TaskDraftOutput output = ai.call(new AiCallRequest<>(
                "task-draft",
                "task-draft",
                () -> taskContext(family, members.findByFamilyId(familyId), input, today),
                TaskDraftOutput.class,
                () -> fakeTaskDraftJson(input)));
        // Members are only needed to validate a model-assigned assignee; fake and
        // unassigned outputs must not pay for the query.
        List<Member> memberList = output.assignedMemberId() == null ? List.of() : members.findByFamilyId(familyId);
        return normalizeOutput(output, today, memberList);
    }

    private static String fakeTaskDraftJson(String input) {
        ObjectNode node = JSON.createObjectNode();
        // The fake draft echoes the (already length-validated) input, truncated to
        // the title limit so fake mode follows the same normalization contract.
        node.put("title", input.length() > TITLE_MAX_LENGTH ? input.substring(0, TITLE_MAX_LENGTH) : input);
        node.put("sensitivityLevel", "normal");
        node.put("confidence", 0.6);
        return node.toString();
    }

    private TaskDraft normalizeOutput(TaskDraftOutput output, LocalDate today, List<Member> memberList) {
        return new TaskDraft(
                requiredModelText(output.title(), "模型返回缺少任务标题", TITLE_MAX_LENGTH),
                optionalText(output.description(), DESCRIPTION_MAX_LENGTH),
                output.dueDate() == null ? today : output.dueDate(),
                output.dueTime(),
                normalizeAssignedMember(output.assignedMemberId(), memberList),
                normalizeSensitivity(output.sensitivityLevel()),
                "ai_inbox",
                null,
                normalizeConfidence(output.confidence()),
                optionalText(output.clarificationQuestion(), CLARIFICATION_MAX_LENGTH));
    }

    private String taskContext(Family family, List<Member> memberList, String input, LocalDate today) {
        StringBuilder sb = new StringBuilder();
        sb.append("# family\n");
        sb.append("name: ").append(family.name()).append("\n");
        sb.append("timezone: ").append(family.timezone()).append("\n");
        sb.append("localDate: ").append(today).append("\n\n");
        sb.append("# members\n");
        for (Member member : memberList) {
            sb.append("- id ").append(member.id())
                    .append(" name ").append(member.displayName())
                    .append(" role ").append(member.role());
            if (member.notes() != null && !member.notes().isBlank()) {
                sb.append(" notes ").append(limit(member.notes(), CONTEXT_ITEM_MAX_LENGTH));
            }
            sb.append("\n");
        }
        sb.append("\n# userInput\n").append(input).append("\n");
        sb.append("\n# recentJournals\n");
        journals.recent(family.id(), today.minusDays(7), today.plusDays(1)).stream()
                .filter(DailyJournal::aiAllowed)
                .limit(12)
                .forEach(journal -> sb.append("- ")
                        .append(journal.journalDate())
                        .append(" tags ").append(journal.tags())
                        .append(" mood ").append(journal.mood())
                        .append(" content ").append(limit(journal.content(), CONTEXT_ITEM_MAX_LENGTH))
                        .append("\n"));
        sb.append("\n# memories\n");
        memories.findByFamilyIdOrderByOccurredDateDesc(family.id()).stream()
                .limit(12)
                .forEach(memory -> sb.append("- ")
                        .append(memory.occurredDate())
                        .append(" ")
                        .append(limit(memory.title(), CONTEXT_ITEM_MAX_LENGTH))
                        .append(": ")
                        .append(limit(memory.content(), CONTEXT_ITEM_MAX_LENGTH))
                        .append("\n"));
        return sb.toString();
    }

    private Family requireFamily(Long familyId) {
        return families.findById(familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "家庭档案不存在"));
    }

    private LocalDate familyToday(Family family) {
        try {
            return LocalDate.now(clock.withZone(ZoneId.of(family.timezone())));
        } catch (DateTimeException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭时区无效");
        }
    }

    private Long normalizeAssignedMember(Long assignedMemberId, List<Member> memberList) {
        if (assignedMemberId == null) {
            return null;
        }
        return memberList.stream().map(Member::id).anyMatch(assignedMemberId::equals)
                ? assignedMemberId
                : null;
    }

    private static String suggestionDescription(AiSuggestion suggestion) {
        StringBuilder sb = new StringBuilder();
        if (suggestion.reason() != null && !suggestion.reason().isBlank()) {
            sb.append("理由：").append(suggestion.reason().trim());
        }
        if (suggestion.steps() != null && !suggestion.steps().isEmpty()) {
            if (!sb.isEmpty()) {
                sb.append("\n\n");
            }
            sb.append("步骤：");
            int index = 1;
            for (String step : suggestion.steps()) {
                if (step != null && !step.isBlank()) {
                    sb.append("\n").append(index++).append(". ").append(step.trim());
                }
            }
        }
        if (suggestion.suggestedWords() != null && !suggestion.suggestedWords().isBlank()) {
            if (!sb.isEmpty()) {
                sb.append("\n\n");
            }
            sb.append("建议话术：").append(suggestion.suggestedWords().trim());
        }
        return optionalText(sb.toString(), DESCRIPTION_MAX_LENGTH);
    }

    private static String normalizeSensitivity(String value) {
        String normalized = optionalText(value, CONTEXT_ITEM_MAX_LENGTH);
        return SENSITIVITIES.contains(normalized) ? normalized : "normal";
    }

    private static double normalizeConfidence(Double value) {
        if (value == null) {
            return 0.7;
        }
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static String requiredText(String value, String message, int maxLength) {
        String normalized = optionalText(value, maxLength);
        if (normalized == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, message);
        }
        return normalized;
    }

    private static String requiredModelText(String value, String message, int maxLength) {
        String normalized = optionalText(value, maxLength);
        if (normalized == null) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, message);
        }
        return normalized;
    }

    private static String optionalText(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isBlank()) {
            return null;
        }
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private static String limit(String value, int maxLength) {
        String normalized = optionalText(value, maxLength);
        return normalized == null ? "" : normalized;
    }
}
