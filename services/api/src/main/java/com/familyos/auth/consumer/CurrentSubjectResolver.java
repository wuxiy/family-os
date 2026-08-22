package com.familyos.auth.consumer;

import cn.dev33.satoken.stp.StpUtil;
import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** 从 Sa-Token 会话解析当前主体；禁用账号立即踢出会话。 */
@Service
public class CurrentSubjectResolver {

    public static final String MEMBER_LOGIN_PREFIX = "member:";

    private final MemberAccountRepository accounts;
    private final FamilyRepository families;

    public CurrentSubjectResolver(MemberAccountRepository accounts, FamilyRepository families) {
        this.accounts = accounts;
        this.families = families;
    }

    public static String memberLoginId(Long accountId) {
        return MEMBER_LOGIN_PREFIX + accountId;
    }

    public CurrentSubject current() {
        if (!StpUtil.isLogin()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "需要先登录");
        }
        String loginId = StpUtil.getLoginIdAsString();
        if ("owner".equals(loginId)) {
            return new CurrentSubject.OwnerSubject(families.single().id());
        }
        if (loginId.startsWith(MEMBER_LOGIN_PREFIX)) {
            long accountId = parseAccountId(loginId);
            Optional<MemberAccount> account = accounts.findAccountById(accountId);
            if (account.isEmpty()) {
                StpUtil.logout(loginId);
                throw new BusinessException(ErrorCode.UNAUTHORIZED, "登录状态已失效，请重新登录");
            }
            MemberAccount member = account.get();
            if (member.disabled()) {
                // 禁用账号：立即踢出该账号的全部既有会话。
                StpUtil.logout(loginId);
                throw new BusinessException(ErrorCode.UNAUTHORIZED, "账号已停用");
            }
            return new CurrentSubject.MemberSubject(member.familyId(), member.id(), member.memberId());
        }
        throw new BusinessException(ErrorCode.UNAUTHORIZED, "需要先登录");
    }

    private static long parseAccountId(String loginId) {
        try {
            return Long.parseLong(loginId.substring(MEMBER_LOGIN_PREFIX.length()));
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "需要先登录");
        }
    }
}
