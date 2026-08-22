package com.familyos.journal;

import com.familyos.auth.consumer.CurrentSubject;
import com.familyos.auth.consumer.CurrentSubjectResolver;
import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/journals")
public class JournalController {
    private final JournalService service;
    private final FamilyRepository families;
    private final CurrentSubjectResolver subjects;
    private final Clock clock;

    public JournalController(JournalService service, FamilyRepository families, CurrentSubjectResolver subjects,
            Clock clock) {
        this.service = service;
        this.families = families;
        this.subjects = subjects;
        this.clock = clock;
    }

    @GetMapping
    public List<DailyJournal> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "7") int days) {
        var family = families.single();
        Long familyId = family.id();
        if (date != null) {
            return service.byDate(familyId, date);
        }
        if (from == null && to == null) {
            validateDays(days);
            LocalDate today = LocalDate.now(clock.withZone(familyZone(family.timezone())));
            return service.recent(familyId, today.minusDays(days - 1L), today.plusDays(1));
        }
        if (from == null || to == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "from 和 to 不能为空");
        }
        if (to.isBefore(from)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "to 不能早于 from");
        }
        return service.recent(familyId, from, to.plusDays(1));
    }

    @GetMapping("/recent-days")
    public List<JournalDayStatus> recentDays(@RequestParam(defaultValue = "7") int days) {
        var family = families.single();
        LocalDate today = LocalDate.now(clock.withZone(familyZone(family.timezone())));
        return service.recentDays(family.id(), today, days);
    }

    @GetMapping("/{id}")
    public DailyJournal get(@PathVariable Long id) {
        CurrentSubject subject = subjects.current();
        return service.findForFamily(subject.familyId(), id);
    }

    @PostMapping
    public DailyJournal create(@RequestBody JournalRequest req) {
        CurrentSubject subject = subjects.current();
        return service.create(subject.familyId(), req, subject.actor());
    }

    @PutMapping("/{id}")
    public DailyJournal update(@PathVariable Long id, @RequestBody JournalRequest req) {
        CurrentSubject subject = subjects.current();
        return service.update(subject.familyId(), id, req, subject.actor());
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        CurrentSubject subject = subjects.current();
        service.delete(subject.familyId(), id, subject.actor());
    }

    private static ZoneId familyZone(String timezone) {
        try {
            return ZoneId.of(timezone);
        } catch (DateTimeException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭时区无效");
        }
    }

    private static void validateDays(int days) {
        if (days < 1 || days > 31) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "days 必须在 1-31 之间");
        }
    }
}
