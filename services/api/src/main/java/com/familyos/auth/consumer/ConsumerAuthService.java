package com.familyos.auth.consumer;

import com.familyos.auth.invite.InviteCodeService;
import com.familyos.auth.invite.JoinAttemptGuard;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import com.familyos.shared.web.RateLimitedException;
import com.familyos.wechat.ProviderIdentity;
import com.familyos.wechat.WechatIdentityProvider;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * C 端认证：微信登录（未绑定返回 JOIN_REQUIRED）、邀请码加入（限流 + 事务
 * 核销）、会话信息与退出。member loginId 为 member:{accountId}。
 */
@Service
@ConditionalOnProperty(prefix = "familyos.c-end", name = "enabled", havingValue = "true")
public class ConsumerAuthService {

    private final WechatIdentityProvider provider;
    private final MemberAccountRepository accounts;
    private final InviteCodeService inviteService;
    private final JoinAttemptGuard joinGuard;
    private final FamilyRepository families;

    public ConsumerAuthService(
            WechatIdentityProvider provider,
            MemberAccountRepository accounts,
            InviteCodeService inviteService,
            JoinAttemptGuard joinGuard,
            FamilyRepository families) {
        this.provider = provider;
        this.accounts = accounts;
        this.inviteService = inviteService;
        this.joinGuard = joinGuard;
        this.families = families;
    }

    public LoginResult wechatLogin(String code) {
        ProviderIdentity identity = provider.resolve(code);
        AccountIdentity bound = accounts.findIdentity(
                identity.provider(), identity.providerAppId(), identity.providerSubject())
                .orElseThrow(() -> new BusinessException(ErrorCode.JOIN_REQUIRED, "该微信尚未加入家庭，请使用邀请码加入"));
        MemberAccount account = accounts.findAccountById(bound.accountId())
                .orElseThrow(() -> new BusinessException(ErrorCode.JOIN_REQUIRED, "该微信尚未加入家庭，请使用邀请码加入"));
        requireActive(account);
        accounts.touchAccountLogin(account.id());
        accounts.touchIdentityLogin(bound.id());
        String token = login(account);
        return new LoginResult(token, memberView(account), familyView(account.familyId()), false);
    }

    public LoginResult join(String inviteCode, String wechatCode, String clientIp) {
        String digest = inviteService.digest(inviteCode);
        Long retryAfterSeconds = joinGuard.checkLimited(clientIp, digest);
        if (retryAfterSeconds != null) {
            throw new RateLimitedException("尝试次数过多，请稍后再试", retryAfterSeconds);
        }
        ProviderIdentity identity = provider.resolve(wechatCode);
        InviteCodeService.RedeemResult result;
        try {
            result = inviteService.redeem(digest, identity);
        } catch (BusinessException e) {
            if (e.code() == ErrorCode.INVITE_UNAVAILABLE) {
                joinGuard.recordFailure(clientIp, digest);
            }
            throw e;
        }
        joinGuard.reset(clientIp, digest);
        MemberAccount account = result.account();
        requireActive(account);
        accounts.touchAccountLogin(account.id());
        String token = login(account);
        return new LoginResult(token, memberView(account), familyView(account.familyId()), !result.idempotentRejoin());
    }

    public CSessionMe me(CurrentSubject.MemberSubject subject) {
        MemberAccount account = accounts.findAccountById(subject.accountId())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "登录状态已失效，请重新登录"));
        requireActive(account);
        List<AccountIdentity> identities = accounts.findIdentitiesByAccount(account.id());
        return new CSessionMe(
                memberView(account),
                familyView(account.familyId()),
                identities.stream().map(identity -> new CSessionIdentity(
                        identity.id(), identity.provider(), identity.providerAppId(), identity.createdAt())).toList());
    }

    private static void requireActive(MemberAccount account) {
        if (account.disabled()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "账号已停用");
        }
    }

    private String login(MemberAccount account) {
        String loginId = CurrentSubjectResolver.memberLoginId(account.id());
        cn.dev33.satoken.stp.StpUtil.login(loginId);
        return cn.dev33.satoken.stp.StpUtil.getTokenValue();
    }

    private CMemberView memberView(MemberAccount account) {
        return new CMemberView(account.id(), account.memberId(), account.displayName(), account.role(),
                account.familyId());
    }

    private CFamilySummary familyView(Long familyId) {
        Family family = families.findById(familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "家庭档案不存在"));
        return new CFamilySummary(family.id(), family.name(), family.timezone());
    }

    public record CMemberView(Long accountId, Long memberId, String displayName, String role, Long familyId) {}

    public record CFamilySummary(Long id, String name, String timezone) {}

    public record CSessionIdentity(Long id, String provider, String providerAppId,
            java.time.Instant createdAt) {}

    public record CSessionMe(CMemberView member, CFamilySummary family, List<CSessionIdentity> identities) {}

    public record LoginResult(String token, CMemberView member, CFamilySummary family, boolean joinedNow) {}
}
