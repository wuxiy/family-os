package com.familyos.auth.invite;

import com.familyos.activity.ActivityEventService;
import com.familyos.activity.ActorRef;
import com.familyos.auth.consumer.AccountIdentity;
import com.familyos.auth.consumer.MemberAccount;
import com.familyos.auth.consumer.MemberAccountRepository;
import com.familyos.family.MemberRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 一次性指定成员邀请码：Owner 签发（明文只返回一次）、核销（行锁事务）与撤销。
 * 服务端只保存 HMAC-SHA256 摘要与提示，不保存明文。
 */
@Service
public class InviteCodeService {

    /** 排除 0/O/1/I/L 的易读字符集（32 个字符，8 位约 40 bit 熵）。 */
    static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    static final int CODE_LENGTH = 8;
    private static final int MAX_GENERATE_ATTEMPTS = 8;

    private final InviteCodeRepository invites;
    private final MemberRepository members;
    private final MemberAccountRepository accounts;
    private final ActivityEventService events;
    private final InviteProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public InviteCodeService(
            InviteCodeRepository invites,
            MemberRepository members,
            MemberAccountRepository accounts,
            ActivityEventService events,
            InviteProperties properties,
            Clock clock) {
        this.invites = invites;
        this.members = members;
        this.accounts = accounts;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    public String digest(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            throw unavailable();
        }
        String normalized = rawCode.trim().toUpperCase(Locale.ROOT);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(properties.getPepper().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hashed = mac.doFinal(normalized.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hashed.length * 2);
            for (byte b : hashed) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("邀请码摘要计算失败", e);
        }
    }

    /** Owner 签发：仅可为指定现有家庭成员签发，返回一次明文。 */
    @Transactional
    public IssuedInviteCode create(Long familyId, Long targetMemberId) {
        var member = members.findById(targetMemberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "目标家庭成员不存在"));
        if (!familyId.equals(member.familyId())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "目标成员不属于当前家庭");
        }
        Instant now = Instant.now(clock);
        Instant expiresAt = now.plus(Duration.ofHours(Math.max(1, properties.getTtlHours())));
        for (int attempt = 0; attempt < MAX_GENERATE_ATTEMPTS; attempt++) {
            String code = generateCode();
            String codeDigest = digest(code);
            if (invites.digestExists(codeDigest)) {
                continue; // 碰撞：重新生成，不覆盖既有邀请码
            }
            InviteCodeRecord saved = invites.insert(new InviteCodeRecord(
                    null, familyId, targetMemberId, codeDigest, codeHint(code), expiresAt, null, null, null, now));
            return new IssuedInviteCode(saved.id(), code, saved.expiresAt(), targetMemberId);
        }
        throw new IllegalStateException("邀请码生成失败，请重试");
    }

    public List<InviteCodeView> list(Long familyId) {
        Instant now = Instant.now(clock);
        return invites.findByFamilyId(familyId).stream()
                .map(invite -> toView(invite, now))
                .toList();
    }

    /** 撤销仅对未使用邀请码有效。 */
    @Transactional
    public InviteCodeView revoke(Long familyId, Long id) {
        InviteCodeRecord invite = invites.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "邀请码不存在"));
        if (!familyId.equals(invite.familyId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "邀请码不存在");
        }
        if (invite.revoked()) {
            return toView(invite, Instant.now(clock));
        }
        if (invite.used()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "邀请码已被使用，不能撤销");
        }
        invites.revoke(id, Instant.now(clock));
        return toView(invites.findById(id).orElseThrow(), Instant.now(clock));
    }

    /**
     * 核销（join 事务核心）：行锁读取邀请码，依次校验目标成员、过期、撤销与
     * 使用状态，再创建/复用账号并绑定平台身份。任何失败都不消耗邀请码。
     */
    @Transactional
    public RedeemResult redeem(
            String codeDigest,
            com.familyos.wechat.ProviderIdentity identity) {
        InviteCodeRecord invite = invites.findByDigestForUpdate(codeDigest)
                .orElseThrow(this::unavailable);
        Instant now = Instant.now(clock);
        if (invite.revoked() || invite.expired(now)) {
            throw unavailable();
        }
        AccountIdentity existingIdentity =
                accounts.findIdentity(identity.provider(), identity.providerAppId(), identity.providerSubject())
                        .orElse(null);
        if (invite.used()) {
            // 已核销：仅同一身份重复提交同一已成功请求时幂等恢复会话。
            if (existingIdentity != null && invite.redeemedAccountId() != null
                    && invite.redeemedAccountId().equals(existingIdentity.accountId())) {
                MemberAccount account = accounts.findAccountById(existingIdentity.accountId())
                        .orElseThrow(this::unavailable);
                requireNotDisabled(account);
                return new RedeemResult(account, true);
            }
            throw unavailable(); // 已被其他身份使用
        }
        if (existingIdentity != null) {
            // 邀请码可用但平台身份已绑定其他账号：加入无意义。
            throw new BusinessException(ErrorCode.IDENTITY_ALREADY_BOUND, "该微信已绑定家庭成员账号，请直接登录");
        }
        var member = members.findById(invite.targetMemberId())
                .orElseThrow(this::unavailable);
        MemberAccount account = accounts.findAccountByMemberId(member.id())
                .orElseGet(() -> accounts.insertAccount(member.id()));
        requireNotDisabled(account);
        // 同一账号在同一 provider/App 下只允许一个身份（V15 唯一约束的显式前置校验）。
        boolean sameProviderBound = accounts.findIdentitiesByAccount(account.id()).stream()
                .anyMatch(bound -> bound.provider().equals(identity.provider())
                        && bound.providerAppId().equals(identity.providerAppId()));
        if (sameProviderBound) {
            throw new BusinessException(ErrorCode.IDENTITY_ALREADY_BOUND, "该账号已绑定此平台的其他身份，请直接登录");
        }
        AccountIdentity boundIdentity = accounts.insertIdentity(
                account.id(), identity.provider(), identity.providerAppId(), identity.providerSubject());
        invites.markUsed(invite.id(), account.id(), now);
        events.record(invite.familyId(), ActorRef.member(account.id(), account.memberId()),
                "invite_code.redeemed", "invite_code", invite.id(),
                Map.of("identityId", boundIdentity.id()));
        events.record(invite.familyId(), ActorRef.member(account.id(), account.memberId()),
                "identity.bound", "account_identity", boundIdentity.id(),
                Map.of("provider", identity.provider()));
        return new RedeemResult(account, false);
    }

    private static void requireNotDisabled(MemberAccount account) {
        if (account.disabled()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "账号已停用");
        }
    }

    private BusinessException unavailable() {
        return new BusinessException(ErrorCode.INVITE_UNAVAILABLE, "邀请码无效或不可用，请向家庭管理员确认");
    }

    private String generateCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    private InviteCodeView toView(InviteCodeRecord invite, Instant now) {
        String status = invite.revoked() ? "disabled"
                : invite.used() ? "used"
                : invite.expired(now) ? "expired"
                : "active";
        return new InviteCodeView(
                invite.id(),
                invite.codeHint(),
                invite.targetMemberId(),
                null,
                invite.expiresAt(),
                invite.usedAt(),
                invite.disabledAt(),
                invite.createdAt(),
                status);
    }

    private static String codeHint(String code) {
        return code.substring(0, 2) + "…（" + CODE_LENGTH + " 位）";
    }

    /** 创建响应：明文只在这里出现一次。 */
    public record IssuedInviteCode(Long id, String code, Instant expiresAt, Long targetMemberId) {}

    public record InviteCodeView(
            Long id,
            String codeHint,
            Long targetMemberId,
            String targetMemberName,
            Instant expiresAt,
            Instant usedAt,
            Instant disabledAt,
            Instant createdAt,
            String status) {}

    public record RedeemResult(MemberAccount account, boolean idempotentRejoin) {}
}
