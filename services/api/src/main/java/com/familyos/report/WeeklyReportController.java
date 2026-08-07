package com.familyos.report;

import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports/weekly")
public class WeeklyReportController {

    private final WeeklyReportService service;
    private final FamilyRepository families;

    public WeeklyReportController(WeeklyReportService service, FamilyRepository families) {
        this.service = service;
        this.families = families;
    }

    public record WeeklyReportView(WeeklyReport report) {}

    public record WeeklyReportSummary(
            LocalDate weekStart,
            boolean hasNarrative,
            Instant updatedAt) {}

    public record GenerateRequest(LocalDate weekStart) {}

    /** Returns the report for the week, or {report: null} when absent. */
    @GetMapping
    public WeeklyReportView get(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week) {
        if (week == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "week 不能为空");
        }
        return new WeeklyReportView(service.get(families.single().id(), week));
    }

    @GetMapping("/list")
    public List<WeeklyReportSummary> list() {
        return service.history(families.single().id()).stream()
                .map(report -> new WeeklyReportSummary(
                        report.weekStart(), report.narrative() != null, report.updatedAt()))
                .toList();
    }

    /** weekStart may be omitted to (re)generate the current week. */
    @PostMapping("/generate")
    public WeeklyReportView generate(@RequestBody(required = false) GenerateRequest request) {
        return new WeeklyReportView(
                service.generate(families.single().id(), request == null ? null : request.weekStart()));
    }

    @DeleteMapping
    public void delete(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week) {
        service.delete(families.single().id(), week);
    }
}
