package com.familyos.family;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import org.springframework.data.repository.CrudRepository;

public interface FamilyRepository extends CrudRepository<Family, Long> {
    default Family single() {
        var iterator = findAll().iterator();
        return iterator.hasNext() ? iterator.next() : fail();
    }

    private static Family fail() {
        throw new BusinessException(ErrorCode.NOT_FOUND, "家庭档案不存在");
    }
}
