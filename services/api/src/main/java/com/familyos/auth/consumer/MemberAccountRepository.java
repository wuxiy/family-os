package com.familyos.auth.consumer;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/**
 * member_accounts / account_identities 存储。familyId 由成员派生（JOIN），
 * 不在账号表冗余存储，避免不一致。
 */
@Repository
public class MemberAccountRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<MemberAccount> accountMapper = (rs, rowNum) -> new MemberAccount(
            rs.getLong("id"),
            rs.getLong("member_id"),
            rs.getLong("family_id"),
            rs.getString("display_name"),
            rs.getString("role"),
            rs.getTimestamp("disabled_at") != null,
            rs.getTimestamp("last_login_at") == null ? null : rs.getTimestamp("last_login_at").toInstant(),
            rs.getTimestamp("created_at").toInstant());

    private final RowMapper<AccountIdentity> identityMapper = (rs, rowNum) -> new AccountIdentity(
            rs.getLong("id"),
            rs.getLong("account_id"),
            rs.getString("provider"),
            rs.getString("provider_app_id"),
            rs.getString("provider_subject"),
            rs.getTimestamp("created_at").toInstant());

    public MemberAccountRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String ACCOUNT_SELECT = """
            SELECT a.id, a.member_id, m.family_id, m.display_name, m.role,
                   a.disabled_at, a.last_login_at, a.created_at
            FROM member_accounts a JOIN family_members m ON m.id = a.member_id
            """;

    public Optional<MemberAccount> findAccountById(Long id) {
        return jdbc.query(ACCOUNT_SELECT + " WHERE a.id = ?", accountMapper, id).stream().findFirst();
    }

    public Optional<MemberAccount> findAccountByMemberId(Long memberId) {
        return jdbc.query(ACCOUNT_SELECT + " WHERE a.member_id = ?", accountMapper, memberId).stream().findFirst();
    }

    public MemberAccount insertAccount(Long memberId) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO member_accounts (member_id) VALUES (?)", new String[] {"id"});
            ps.setLong(1, memberId);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("账号保存失败");
        }
        return findAccountById(key.longValue()).orElseThrow();
    }

    public Optional<AccountIdentity> findIdentity(String provider, String providerAppId, String providerSubject) {
        return jdbc.query(
                """
                SELECT id, account_id, provider, provider_app_id, provider_subject, created_at
                FROM account_identities
                WHERE provider = ? AND provider_app_id = ? AND provider_subject = ?
                """,
                identityMapper,
                provider,
                providerAppId,
                providerSubject).stream().findFirst();
    }

    public List<AccountIdentity> findIdentitiesByAccount(Long accountId) {
        return jdbc.query(
                """
                SELECT id, account_id, provider, provider_app_id, provider_subject, created_at
                FROM account_identities WHERE account_id = ? ORDER BY id
                """,
                identityMapper,
                accountId);
    }

    public AccountIdentity insertIdentity(Long accountId, String provider, String providerAppId, String providerSubject) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    """
                    INSERT INTO account_identities (account_id, provider, provider_app_id, provider_subject)
                    VALUES (?, ?, ?, ?)
                    """,
                    new String[] {"id"});
            ps.setLong(1, accountId);
            ps.setString(2, provider);
            ps.setString(3, providerAppId);
            ps.setString(4, providerSubject);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("身份保存失败");
        }
        return findIdentity(provider, providerAppId, providerSubject).orElseThrow();
    }

    public void touchAccountLogin(Long accountId) {
        jdbc.update("UPDATE member_accounts SET last_login_at = ?, updated_at = ? WHERE id = ?",
                Timestamp.from(Instant.now()), Timestamp.from(Instant.now()), accountId);
    }

    public void touchIdentityLogin(Long identityId) {
        jdbc.update("UPDATE account_identities SET last_login_at = ? WHERE id = ?",
                Timestamp.from(Instant.now()), identityId);
    }

    public void disableAccount(Long accountId) {
        jdbc.update("UPDATE member_accounts SET disabled_at = ?, updated_at = ? WHERE id = ?",
                Timestamp.from(Instant.now()), Timestamp.from(Instant.now()), accountId);
    }
}
