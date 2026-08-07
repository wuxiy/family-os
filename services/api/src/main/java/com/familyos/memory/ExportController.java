package com.familyos.memory;

import com.familyos.family.DataExportService;
import com.familyos.family.FamilyRepository;
import com.familyos.journal.DailyJournal;
import com.familyos.journal.JournalService;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/export")
public class ExportController {
    private final FamilyRepository families;
    private final JournalService journals;
    private final MemoryRepository memories;
    private final DataExportService dataExport;

    public ExportController(FamilyRepository families, JournalService journals, MemoryRepository memories,
                            DataExportService dataExport) {
        this.families = families;
        this.journals = journals;
        this.memories = memories;
        this.dataExport = dataExport;
    }

    /**
     * Full-family JSON export covering every table. Attachment filename is
     * date-stamped; content structure is documented in DataExportService.
     */
    @GetMapping("/full")
    public ResponseEntity<String> full() {
        String json = dataExport.exportFullJson();
        String date = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.valueOf("application/json; charset=UTF-8"));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("familyos-full-export-" + date + ".json")
                .build());
        return ResponseEntity.ok().headers(headers).body(json);
    }

    @GetMapping("/monthly")
    public ResponseEntity<String> monthly(@RequestParam String month) {
        YearMonth yearMonth = parseMonth(month);
        Long familyId = families.single().id();
        LocalDate start = yearMonth.atDay(1);
        LocalDate end = yearMonth.plusMonths(1).atDay(1);

        List<DailyJournal> journalRows = journals.recent(familyId, start, end).stream()
                .sorted(Comparator.comparing(DailyJournal::journalDate).thenComparing(DailyJournal::createdAt))
                .toList();
        List<FamilyMemory> memoryRows = memories.findByFamilyIdOrderByOccurredDateDesc(familyId).stream()
                .filter(memory -> !memory.occurredDate().isBefore(start) && memory.occurredDate().isBefore(end))
                .sorted(Comparator.comparing(FamilyMemory::occurredDate).thenComparing(FamilyMemory::createdAt))
                .toList();

        String markdown = render(yearMonth, journalRows, memoryRows);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.valueOf("text/markdown; charset=UTF-8"));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("familyos-" + yearMonth + ".md")
                .build());
        return ResponseEntity.ok().headers(headers).body(markdown);
    }

    private static YearMonth parseMonth(String month) {
        try {
            return YearMonth.parse(month);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "month 必须是 YYYY-MM");
        }
    }

    private static String render(YearMonth month, List<DailyJournal> journals, List<FamilyMemory> memories) {
        StringBuilder md = new StringBuilder();
        md.append("# ").append(month).append(" 家庭记录\n\n");
        md.append("## 每日日志\n\n");
        if (journals.isEmpty()) {
            md.append("本月暂无日志。\n\n");
        }
        LocalDate currentDate = null;
        for (DailyJournal journal : journals) {
            if (!journal.journalDate().equals(currentDate)) {
                currentDate = journal.journalDate();
                md.append("### ").append(currentDate).append("\n\n");
            }
            md.append("- ").append(journal.content()).append("\n");
            if (!journal.tags().isEmpty()) {
                md.append("  - 标签：").append(String.join("、", journal.tags())).append("\n");
            }
            if (journal.memorableMoment() != null && !journal.memorableMoment().isBlank()) {
                md.append("  - 值得保存：").append(journal.memorableMoment()).append("\n");
            }
            if (journal.tomorrowAttention() != null && !journal.tomorrowAttention().isBlank()) {
                md.append("  - 明天注意：").append(journal.tomorrowAttention()).append("\n");
            }
            md.append("\n");
        }

        md.append("## 已确认家庭记忆\n\n");
        if (memories.isEmpty()) {
            md.append("本月暂无已确认记忆。\n");
        }
        for (FamilyMemory memory : memories) {
            md.append("- **").append(memory.title()).append("**（").append(memory.occurredDate()).append("）\n");
            md.append("  - ").append(memory.content()).append("\n");
            if (!memory.tags().isEmpty()) {
                md.append("  - 标签：").append(String.join("、", memory.tags())).append("\n");
            }
            md.append("\n");
        }
        return md.toString();
    }
}
