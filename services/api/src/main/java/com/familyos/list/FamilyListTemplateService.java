package com.familyos.list;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Manual list templates: reusable snapshots of title/type/item texts.
 * Templates never reference list instances, so deleting one (or the list
 * built from it) leaves the other untouched. No AI involvement.
 */
@Service
public class FamilyListTemplateService {

    static final Set<String> LIST_TYPES = Set.of("shopping", "packing", "medical", "activity", "other");
    private static final int MAX_ITEMS = 100;

    private final FamilyListTemplateRepository repository;

    public FamilyListTemplateService(FamilyListTemplateRepository repository) {
        this.repository = repository;
    }

    public List<FamilyListTemplate> list(Long familyId) {
        return repository.listByFamily(familyId);
    }

    public FamilyListTemplate create(Long familyId, FamilyListTemplateRequest request) {
        String title = request.title().strip();
        if (title.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "模板标题不能为空");
        }
        if (!LIST_TYPES.contains(request.listType())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "未知的清单类型: " + request.listType());
        }
        List<String> items = request.items().stream().map(String::strip).filter(value -> !value.isEmpty()).toList();
        if (items.size() > MAX_ITEMS) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "模板条目最多 100 项");
        }
        return repository.insert(new FamilyListTemplate(
                null, familyId, title, request.listType(), items, null, null));
    }

    public void delete(Long familyId, Long id) {
        if (!repository.delete(familyId, id)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "模板不存在");
        }
    }
}
