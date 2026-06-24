package com.familyos.journal;

import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JournalService {
    private static final int CONTENT_MAX_LENGTH = 5000;
    private static final int DETAIL_MAX_LENGTH = 1000;
    private static final Set<String> MOODS = Set.of("relaxed", "tired", "anxious", "happy", "angry", "sad");
    private static final Set<String> SENSITIVITIES = Set.of("normal", "private", "sensitive");
    private static final Set<String> TAGS = Set.of("育儿", "伴侣", "老人", "冲突", "记忆", "健康", "其他");

    private final JournalRepository journals;
    private final MemberRepository members;
    private final FamilyRepository families;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public JournalService(
            JournalRepository journals,
            MemberRepository members,
            FamilyRepository families,
            JdbcTemplate jdbc,
            Clock clock) {
        this.journals = journals;
        this.members = members;
        this.families = families;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional
    public DailyJournal create(Long familyId, JournalRequest req) {
        requireRequest(req);
        ValidatedJournalRequest validated = validate(req, null, familyToday(familyId));
        validateMemberReferences(familyId, validated.authorMemberId(), validated.involvedMemberIds());
        Instant now = Instant.now(clock);
        DailyJournal journal = new DailyJournal(null, familyId, validated.authorMemberId(), validated.journalDate(),
                validated.content(), validated.involvedMemberIds(), validated.tags(), validated.mood(),
                validated.hasConflict(), validated.memorableMoment(), validated.tomorrowAttention(),
                validated.sensitivityLevel(), validated.aiAllowed(), validated.memoryCandidateAllowed(),
                now, now);
        DailyJournal saved = journals.insert(journal);
        markStale(familyId, validated.journalDate());
        return saved;
    }

    @Transactional
    public DailyJournal update(Long id, JournalRequest req) {
        DailyJournal existing = journals.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "记录不存在"));
        requireRequest(req);
        ValidatedJournalRequest validated = validate(req, existing, familyToday(existing.familyId()));
        validateMemberReferences(existing.familyId(), validated.authorMemberId(), validated.involvedMemberIds());
        DailyJournal updated = new DailyJournal(existing.id(), existing.familyId(), validated.authorMemberId(),
                validated.journalDate(), validated.content(), validated.involvedMemberIds(), validated.tags(),
                validated.mood(), validated.hasConflict(), validated.memorableMoment(), validated.tomorrowAttention(),
                validated.sensitivityLevel(), validated.aiAllowed(), validated.memoryCandidateAllowed(),
                existing.createdAt(), Instant.now(clock));
        DailyJournal saved = journals.update(updated);
        markStale(existing.familyId(), existing.journalDate());
        if (!existing.journalDate().equals(validated.journalDate())) {
            markStale(existing.familyId(), validated.journalDate());
        }
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        DailyJournal existing = journals.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "记录不存在"));
        journals.deleteById(id);
        markStale(existing.familyId(), existing.journalDate());
    }

    public List<DailyJournal> byDate(Long familyId, LocalDate date) {
        return journals.findByFamilyIdAndJournalDateOrderByCreatedAtAsc(familyId, date);
    }

    public List<DailyJournal> recent(Long familyId, LocalDate fromInclusive, LocalDate toExclusive) {
        return journals.findBetweenExclusive(familyId, fromInclusive, toExclusive);
    }

    public List<JournalDayStatus> recentDays(Long familyId, LocalDate familyToday, int days) {
        if (days < 1 || days > 31) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "days 必须在 1-31 之间");
        }
        LocalDate fromInclusive = familyToday.minusDays(days - 1L);
        return journals.countByDateBetween(familyId, fromInclusive, familyToday.plusDays(1));
    }

    private void markStale(Long familyId, LocalDate date) {
        jdbc.update("UPDATE ai_summaries SET stale = true WHERE family_id = ? AND journal_date = ?",
                familyId, date);
    }

    private void validateMemberReferences(Long familyId, Long authorMemberId, List<Long> involvedMemberIds) {
        if (authorMemberId == null && involvedMemberIds.isEmpty()) {
            return;
        }
        Set<Long> familyMemberIds = members.findByFamilyId(familyId).stream()
                .map(Member::id)
                .collect(java.util.stream.Collectors.toSet());
        if (authorMemberId != null && !familyMemberIds.contains(authorMemberId)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "记录人不属于当前家庭");
        }
        if (!familyMemberIds.containsAll(involvedMemberIds)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "涉及成员不属于当前家庭");
        }
    }

    private static ValidatedJournalRequest validate(JournalRequest req, DailyJournal existing, LocalDate today) {
        requireRequest(req);
        LocalDate journalDate = req.journalDate() == null
                ? existing == null ? null : existing.journalDate()
                : req.journalDate();
        if (journalDate == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "记录日期不能为空");
        }
        if (journalDate.isAfter(today)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "记录日期不能晚于今天");
        }

        String content = requiredText(req.content(), "记录内容不能为空");
        if (content.length() > CONTENT_MAX_LENGTH) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "记录内容不能超过 5000 字");
        }

        String memorableMoment = optionalText(req.memorableMoment(), DETAIL_MAX_LENGTH, "值得保存的瞬间不能超过 1000 字");
        String tomorrowAttention = optionalText(req.tomorrowAttention(), DETAIL_MAX_LENGTH, "明天需要注意不能超过 1000 字");
        String mood = optionalEnum(req.mood(), MOODS, "情绪状态无效");
        String sensitivity = normalizeSensitivity(req.sensitivityLevel(), existing);

        boolean aiAllowed = req.aiAllowed() == null ? existing == null || existing.aiAllowed() : req.aiAllowed();
        boolean requestedMemoryCandidateAllowed = req.memoryCandidateAllowed() == null
                ? existing == null || existing.memoryCandidateAllowed()
                : req.memoryCandidateAllowed();

        return new ValidatedJournalRequest(
                journalDate,
                req.authorMemberId(),
                content,
                distinctLongs(req.involvedMemberIds()),
                validateTags(req.tags()),
                mood,
                Boolean.TRUE.equals(req.hasConflict()),
                memorableMoment,
                tomorrowAttention,
                sensitivity,
                aiAllowed,
                aiAllowed && requestedMemoryCandidateAllowed);
    }

    private LocalDate familyToday(Long familyId) {
        Family family = families.findById(familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "家庭档案不存在"));
        try {
            return LocalDate.now(clock.withZone(ZoneId.of(family.timezone())));
        } catch (DateTimeException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭时区无效");
        }
    }

    private static void requireRequest(JournalRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "记录内容不能为空");
        }
    }

    private static String normalizeSensitivity(String value, DailyJournal existing) {
        if (value == null || value.isBlank()) {
            return existing == null ? "normal" : existing.sensitivityLevel();
        }
        return optionalEnum(value, SENSITIVITIES, "敏感等级无效");
    }

    private static String requiredText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, message);
        }
        return value.trim();
    }

    private static String optionalText(String value, int maxLength, String message) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, message);
        }
        return trimmed;
    }

    private static String optionalEnum(String value, Set<String> allowed, String message) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (!allowed.contains(trimmed)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, message);
        }
        return trimmed;
    }

    private static List<Long> distinctLongs(List<Long> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        return values.stream().filter(value -> value != null).distinct().toList();
    }

    private static List<String> validateTags(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> tags = new LinkedHashSet<>();
        for (String value : values) {
            String tag = value == null ? "" : value.trim();
            if (tag.isBlank()) {
                continue;
            }
            if (!TAGS.contains(tag)) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "场景标签无效");
            }
            tags.add(tag);
        }
        return List.copyOf(tags);
    }

    private record ValidatedJournalRequest(
            LocalDate journalDate,
            Long authorMemberId,
            String content,
            List<Long> involvedMemberIds,
            List<String> tags,
            String mood,
            boolean hasConflict,
            String memorableMoment,
            String tomorrowAttention,
            String sensitivityLevel,
            boolean aiAllowed,
            boolean memoryCandidateAllowed) {}
}
