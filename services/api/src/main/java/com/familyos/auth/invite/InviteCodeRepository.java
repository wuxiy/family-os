package com.familyos.auth.invite;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class InviteCodeRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<InviteCodeRecord> rowMapper = (rs, rowNum) -> new InviteCodeRecord(
            rs.getLong("id"),
            rs.getLong("family_id"),
            rs.getLong("target_member_id"),
            rs.getString("code_digest"),
            rs.getString("code_hint"),
            rs.getTimestamp("expires_at").toInstant(),
            rs.getTimestamp("used_at") == null ? null : rs.getTimestamp("used_at").toInstant(),
            rs.getObject("redeemed_account_id") == null ? null : ((Number) rs.getObject("redeemed_account_id")).longValue(),
            rs.getTimestamp("disabled_at") == null ? null : rs.getTimestamp("disabled_at").toInstant(),
            rs.getTimestamp("created_at").toInstant());

    public InviteCodeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String SELECT = "SELECT * FROM family_invite_codes ";

    public Optional<InviteCodeRecord> findByDigest(String digest) {
        return jdbc.query(SELECT + "WHERE code_digest = ?", rowMapper, digest).stream().findFirst();
    }

    /** 行锁读取：核销事务串行化并发提交，只有一个身份成功。 */
    public Optional<InviteCodeRecord> findByDigestForUpdate(String digest) {
        return jdbc.query(SELECT + "WHERE code_digest = ? FOR UPDATE", rowMapper, digest).stream().findFirst();
    }

    public Optional<InviteCodeRecord> findById(Long id) {
        return jdbc.query(SELECT + "WHERE id = ?", rowMapper, id).stream().findFirst();
    }

    public List<InviteCodeRecord> findByFamilyId(Long familyId) {
        return jdbc.query(SELECT + "WHERE family_id = ? ORDER BY id DESC", rowMapper, familyId);
    }

    public boolean digestExists(String digest) {
        Boolean exists = jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM family_invite_codes WHERE code_digest = ?)", Boolean.class, digest);
        return Boolean.TRUE.equals(exists);
    }

    public InviteCodeRecord insert(InviteCodeRecord invite) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    """
                    INSERT INTO family_invite_codes (
                      family_id, target_member_id, code_digest, code_hint, expires_at, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?)
                    """,
                    new String[] {"id"});
            ps.setLong(1, invite.familyId());
            ps.setLong(2, invite.targetMemberId());
            ps.setString(3, invite.codeDigest());
            ps.setString(4, invite.codeHint());
            ps.setTimestamp(5, java.sql.Timestamp.from(invite.expiresAt()));
            ps.setTimestamp(6, java.sql.Timestamp.from(invite.createdAt()));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("邀请码保存失败");
        }
        return findById(key.longValue()).orElseThrow();
    }

    public void markUsed(Long id, Long redeemedAccountId, Instant usedAt) {
        jdbc.update(
                "UPDATE family_invite_codes SET used_at = ?, redeemed_account_id = ? WHERE id = ?",
                java.sql.Timestamp.from(usedAt),
                redeemedAccountId,
                id);
    }

    public void revoke(Long id, Instant disabledAt) {
        jdbc.update(
                "UPDATE family_invite_codes SET disabled_at = ? WHERE id = ?",
                java.sql.Timestamp.from(disabledAt),
                id);
    }
}
