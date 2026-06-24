package com.familyos.family;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import com.familyos.journal.JournalRepository;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/members")
public class MemberController {
    private static final int DISPLAY_NAME_MAX_LENGTH = 40;
    private static final int NOTES_MAX_LENGTH = 500;
    private static final Set<String> ALLOWED_ROLES = Set.of("father", "mother", "child", "grandmother", "other");

    private final MemberRepository members;
    private final FamilyRepository families;
    private final JournalRepository journals;
    private final Clock clock;

    public MemberController(MemberRepository members, FamilyRepository families, JournalRepository journals, Clock clock) {
        this.members = members;
        this.families = families;
        this.journals = journals;
        this.clock = clock;
    }

    @GetMapping
    public List<Member> list() {
        return members.findByFamilyId(families.single().id());
    }

    @PostMapping
    public Member create(@RequestBody MemberRequest req) {
        Family family = families.single();
        ValidatedMember input = validate(req, familyToday(family.timezone()));
        Long familyId = family.id();
        Instant now = Instant.now(clock);
        return members.save(new Member(null, familyId, input.displayName(), input.role(),
                input.birthDate(), input.notes(), now, now));
    }

    @PutMapping("/{id}")
    public Member update(@PathVariable Long id, @RequestBody MemberRequest req) {
        Family family = families.single();
        Long familyId = family.id();
        Member existing = requireMember(id, familyId);
        ValidatedMember input = validate(req, familyToday(family.timezone()));
        return members.save(new Member(existing.id(), existing.familyId(), input.displayName(), input.role(),
                input.birthDate(), input.notes(), existing.createdAt(), Instant.now(clock)));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        Long familyId = families.single().id();
        requireMember(id, familyId);
        if (journals.existsByFamilyIdAndMemberReference(familyId, id)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "成员已被记录引用，不能删除");
        }
        members.deleteById(id);
    }

    private Member requireMember(Long id, Long familyId) {
        Member existing = members.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "家庭成员不存在"));
        if (!familyId.equals(existing.familyId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "家庭成员不存在");
        }
        return existing;
    }

    private ValidatedMember validate(MemberRequest req, LocalDate today) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "成员信息不能为空");
        }
        String displayName = requiredText(req.displayName(), "成员名称不能为空", DISPLAY_NAME_MAX_LENGTH, "成员名称最多 40 字");
        String role = requiredText(req.role(), "成员角色不能为空", 20, "成员角色无效");
        if (!ALLOWED_ROLES.contains(role)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "成员角色无效");
        }
        if (req.birthDate() != null && req.birthDate().isAfter(today)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "成员生日不能晚于今天");
        }
        String notes = optionalText(req.notes(), NOTES_MAX_LENGTH, "成员备注最多 500 字");
        return new ValidatedMember(displayName, role, req.birthDate(), notes);
    }

    private LocalDate familyToday(String timezone) {
        try {
            return LocalDate.now(clock.withZone(ZoneId.of(timezone)));
        } catch (DateTimeException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭时区无效");
        }
    }

    private static String requiredText(String value, String blankMessage, int maxLength, String longMessage) {
        if (value == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, blankMessage);
        }
        String normalized = value.trim();
        if (normalized.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, blankMessage);
        }
        if (normalized.length() > maxLength) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, longMessage);
        }
        return normalized;
    }

    private static String optionalText(String value, int maxLength, String longMessage) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.isBlank()) {
            return null;
        }
        if (normalized.length() > maxLength) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, longMessage);
        }
        return normalized;
    }

    private record ValidatedMember(String displayName, String role, LocalDate birthDate, String notes) {}
}
