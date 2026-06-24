package com.familyos.family;

import java.util.List;
import org.springframework.data.repository.CrudRepository;

public interface MemberRepository extends CrudRepository<Member, Long> {
    List<Member> findByFamilyId(Long familyId);
}
