package com.familyos.auth.invite;

import com.familyos.family.FamilyRepository;
import com.familyos.family.MemberRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner 邀请码管理（Web 设置页“家庭邀请码”区块）。仅 Owner Cookie 会话
 * 可用：member 白名单默认拒绝（MemberAccessInterceptor），未登录由
 * Sa-Token 过滤器拦截。
 */
@RestController
@RequestMapping("/api/v1/invite-codes")
@ConditionalOnProperty(prefix = "familyos.c-end", name = "enabled", havingValue = "true")
public class InviteCodeController {

    private final InviteCodeService service;
    private final FamilyRepository families;
    private final MemberRepository members;

    public InviteCodeController(InviteCodeService service, FamilyRepository families, MemberRepository members) {
        this.service = service;
        this.families = families;
        this.members = members;
    }

    public record CreateInviteRequest(@NotNull Long memberId) {}

    /** 明文 code 只在本响应中出现一次。 */
    public record CreatedInviteView(Long id, String code, Long targetMemberId, String targetMemberName,
            Instant expiresAt) {}

    public record InviteCodeListItem(Long id, String codeHint, Long targetMemberId, String targetMemberName,
            Instant expiresAt, Instant usedAt, Instant disabledAt, Instant createdAt, String status) {}

    @PostMapping
    public CreatedInviteView create(@Valid @RequestBody CreateInviteRequest req) {
        Long familyId = families.single().id();
        InviteCodeService.IssuedInviteCode issued = service.create(familyId, req.memberId());
        return new CreatedInviteView(
                issued.id(),
                issued.code(),
                issued.targetMemberId(),
                memberName(issued.targetMemberId()),
                issued.expiresAt());
    }

    @GetMapping
    public List<InviteCodeListItem> list() {
        Long familyId = families.single().id();
        return service.list(familyId).stream()
                .map(view -> new InviteCodeListItem(
                        view.id(),
                        view.codeHint(),
                        view.targetMemberId(),
                        memberName(view.targetMemberId()),
                        view.expiresAt(),
                        view.usedAt(),
                        view.disabledAt(),
                        view.createdAt(),
                        view.status()))
                .toList();
    }

    @DeleteMapping("/{id}")
    public InviteCodeListItem revoke(@PathVariable Long id) {
        Long familyId = families.single().id();
        InviteCodeService.InviteCodeView view = service.revoke(familyId, id);
        return new InviteCodeListItem(
                view.id(),
                view.codeHint(),
                view.targetMemberId(),
                memberName(view.targetMemberId()),
                view.expiresAt(),
                view.usedAt(),
                view.disabledAt(),
                view.createdAt(),
                view.status());
    }

    private String memberName(Long memberId) {
        return members.findById(memberId).map(member -> member.displayName()).orElse("未知成员");
    }
}
