package com.familyos.list;

import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FamilyListService {
    private static final int TITLE_MAX_LENGTH = 120;
    private static final int ITEM_MAX_LENGTH = 200;
    private static final int QUANTITY_MAX_LENGTH = 40;
    private static final int NOTE_MAX_LENGTH = 500;
    private static final int ITEM_LIMIT = 100;
    private static final Set<String> LIST_TYPES = Set.of("shopping", "packing", "medical", "activity", "other");
    private static final Set<String> STATUSES = Set.of("active", "completed", "archived");
    private static final Set<String> SOURCE_TYPES = Set.of("manual", "ai_inbox");
    private static final Set<String> SENSITIVITIES = Set.of("normal", "private", "sensitive");

    private final FamilyListRepository lists;
    private final FamilyRepository families;
    private final Clock clock;

    public FamilyListService(FamilyListRepository lists, FamilyRepository families, Clock clock) {
        this.lists = lists;
        this.families = families;
        this.clock = clock;
    }

    public List<FamilyList> list(Long familyId, String status) {
        requireFamily(familyId);
        String normalizedStatus = normalizeEnum(status, STATUSES, "active", "清单状态无效");
        return lists.findByFamilyIdAndStatus(familyId, normalizedStatus);
    }

    public FamilyList find(Long familyId, Long id) {
        requireFamily(familyId);
        return requireList(familyId, id);
    }

    @Transactional
    public FamilyList create(Long familyId, FamilyListRequest req) {
        requireFamily(familyId);
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "清单内容不能为空");
        }
        String sourceType = normalizeEnum(req.sourceType(), SOURCE_TYPES, "manual", "清单来源无效");
        UUID draftKey = validateDraftKey(sourceType, req.sourceDraftKey());
        if (draftKey != null) {
            FamilyList existing = lists.findByFamilyIdAndSourceDraftKey(familyId, draftKey).orElse(null);
            if (existing != null) {
                return existing;
            }
        }
        Instant now = Instant.now(clock);
        List<FamilyListItem> items = normalizeItems(req.items(), now);
        FamilyList list = new FamilyList(
                null,
                familyId,
                requiredText(req.title(), "清单标题不能为空", TITLE_MAX_LENGTH, "清单标题最多 120 字"),
                normalizeEnum(req.listType(), LIST_TYPES, "other", "清单类型无效"),
                req.targetDate(),
                "active",
                sourceType,
                draftKey,
                normalizeEnum(req.sensitivityLevel(), SENSITIVITIES, "normal", "敏感等级无效"),
                null,
                now,
                now,
                items);
        return lists.insert(list);
    }

    @Transactional
    public FamilyList update(Long familyId, Long id, FamilyListPatchRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "清单内容不能为空");
        }
        FamilyList existing = requireMutableList(familyId, id);
        FamilyList updated = new FamilyList(
                existing.id(),
                existing.familyId(),
                requiredText(req.title(), "清单标题不能为空", TITLE_MAX_LENGTH, "清单标题最多 120 字"),
                normalizeEnum(req.listType(), LIST_TYPES, existing.listType(), "清单类型无效"),
                req.targetDate(),
                existing.status(),
                existing.sourceType(),
                existing.sourceDraftKey(),
                normalizeEnum(req.sensitivityLevel(), SENSITIVITIES, existing.sensitivityLevel(), "敏感等级无效"),
                existing.completedAt(),
                existing.createdAt(),
                Instant.now(clock),
                existing.items());
        return lists.update(updated);
    }

    @Transactional
    public FamilyList addItem(Long familyId, Long listId, FamilyListItemRequest req) {
        FamilyList list = requireMutableList(familyId, listId);
        if (lists.itemCount(listId) >= ITEM_LIMIT) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "每张清单最多 100 项");
        }
        Instant now = Instant.now(clock);
        FamilyListItem item = normalizeItem(req, listId, lists.nextPosition(listId), now);
        lists.insertItem(item);
        if ("completed".equals(list.status())) {
            lists.update(withStatus(list, "active", null, now));
        }
        return requireList(familyId, listId);
    }

    @Transactional
    public FamilyList updateItem(Long familyId, Long listId, Long itemId, FamilyListItemPatchRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "清单条目不能为空");
        }
        FamilyList list = requireMutableList(familyId, listId);
        FamilyListItem existing = lists.findItemByIdAndListId(itemId, listId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "清单条目不存在"));
        if (req.position() != null && req.position() != existing.position()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "当前版本暂不支持直接调整条目顺序");
        }
        boolean checked = req.checked() == null ? existing.checked() : req.checked();
        Instant now = Instant.now(clock);
        FamilyListItem updated = new FamilyListItem(
                existing.id(),
                existing.listId(),
                existing.position(),
                req.content() == null
                        ? existing.content()
                        : requiredText(req.content(), "清单条目不能为空", ITEM_MAX_LENGTH, "清单条目最多 200 字"),
                req.quantity() == null
                        ? existing.quantity()
                        : optionalText(req.quantity(), QUANTITY_MAX_LENGTH, "数量最多 40 字"),
                req.note() == null
                        ? existing.note()
                        : optionalText(req.note(), NOTE_MAX_LENGTH, "条目备注最多 500 字"),
                checked,
                checked ? (existing.checkedAt() == null ? now : existing.checkedAt()) : null,
                existing.createdAt(),
                now);
        lists.updateItem(updated);
        if (!checked && "completed".equals(list.status())) {
            lists.update(withStatus(list, "active", null, now));
        } else if (checked && lists.allChecked(listId) && !"completed".equals(list.status())) {
            lists.update(withStatus(list, "completed", now, now));
        }
        return requireList(familyId, listId);
    }

    @Transactional
    public FamilyList deleteItem(Long familyId, Long listId, Long itemId) {
        FamilyList list = requireMutableList(familyId, listId);
        lists.findItemByIdAndListId(itemId, listId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "清单条目不存在"));
        if (lists.itemCount(listId) <= 1) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "清单至少保留一项");
        }
        lists.deleteItem(itemId, listId);
        if ("active".equals(list.status()) && lists.allChecked(listId)) {
            Instant now = Instant.now(clock);
            lists.update(withStatus(list, "completed", now, now));
        }
        return requireList(familyId, listId);
    }

    @Transactional
    public FamilyList complete(Long familyId, Long id) {
        FamilyList existing = requireMutableList(familyId, id);
        if (!lists.allChecked(id)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "还有未完成条目");
        }
        Instant now = Instant.now(clock);
        return lists.update(withStatus(existing, "completed", now, now));
    }

    @Transactional
    public FamilyList reopen(Long familyId, Long id) {
        FamilyList existing = requireList(familyId, id);
        if ("archived".equals(existing.status())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "已归档清单不能重新打开");
        }
        if ("active".equals(existing.status())) {
            return existing;
        }
        Instant now = Instant.now(clock);
        return lists.update(withStatus(existing, "active", null, now));
    }

    @Transactional
    public FamilyList archive(Long familyId, Long id) {
        FamilyList existing = requireList(familyId, id);
        if ("archived".equals(existing.status())) {
            return existing;
        }
        Instant now = Instant.now(clock);
        return lists.update(withStatus(existing, "archived", existing.completedAt(), now));
    }

    private FamilyList requireMutableList(Long familyId, Long id) {
        FamilyList list = requireList(familyId, id);
        if ("archived".equals(list.status())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "已归档清单不能修改");
        }
        return list;
    }

    private FamilyList requireList(Long familyId, Long id) {
        requireFamily(familyId);
        return lists.findByIdAndFamilyId(id, familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "清单不存在"));
    }

    private void requireFamily(Long familyId) {
        families.findById(familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "家庭档案不存在"));
    }

    private static UUID validateDraftKey(String sourceType, UUID draftKey) {
        if ("ai_inbox".equals(sourceType)) {
            if (draftKey == null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "AI 清单缺少草稿标识");
            }
            return draftKey;
        }
        if (draftKey != null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "手动清单不能带 AI 草稿标识");
        }
        return null;
    }

    private static List<FamilyListItem> normalizeItems(List<FamilyListItemRequest> requests, Instant now) {
        if (requests == null || requests.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "清单至少需要一项");
        }
        if (requests.size() > ITEM_LIMIT) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "每张清单最多 100 项");
        }
        for (FamilyListItemRequest request : requests) {
            if (request == null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "清单条目不能为空");
            }
        }
        return java.util.stream.IntStream.range(0, requests.size())
                .mapToObj(index -> normalizeItem(requests.get(index), null, index, now))
                .toList();
    }

    private static FamilyListItem normalizeItem(
            FamilyListItemRequest request,
            Long listId,
            int position,
            Instant now) {
        if (request == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "清单条目不能为空");
        }
        return new FamilyListItem(
                null,
                listId,
                position,
                requiredText(request.content(), "清单条目不能为空", ITEM_MAX_LENGTH, "清单条目最多 200 字"),
                optionalText(request.quantity(), QUANTITY_MAX_LENGTH, "数量最多 40 字"),
                optionalText(request.note(), NOTE_MAX_LENGTH, "条目备注最多 500 字"),
                false,
                null,
                now,
                now);
    }

    private static FamilyList withStatus(
            FamilyList list,
            String status,
            Instant completedAt,
            Instant updatedAt) {
        return new FamilyList(
                list.id(),
                list.familyId(),
                list.title(),
                list.listType(),
                list.targetDate(),
                status,
                list.sourceType(),
                list.sourceDraftKey(),
                list.sensitivityLevel(),
                completedAt,
                list.createdAt(),
                updatedAt,
                list.items());
    }

    private static String requiredText(
            String value,
            String blankMessage,
            int maxLength,
            String longMessage) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, blankMessage);
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, longMessage);
        }
        return trimmed;
    }

    private static String optionalText(String value, int maxLength, String longMessage) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, longMessage);
        }
        return trimmed;
    }

    private static String normalizeEnum(
            String value,
            Set<String> allowed,
            String fallback,
            String message) {
        String normalized = value == null || value.isBlank() ? fallback : value.trim();
        if (!allowed.contains(normalized)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, message);
        }
        return normalized;
    }
}
