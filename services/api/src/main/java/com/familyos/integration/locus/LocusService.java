package com.familyos.integration.locus;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LocusService {
    private static final Logger LOG = LoggerFactory.getLogger(LocusService.class);
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final SecureRandom random = new SecureRandom();
    public LocusService(JdbcTemplate jdbc, ObjectMapper json) { this.jdbc = jdbc; this.json = json; }

    public record Issued(String token, String subjectRef) {}
    public record Credential(long id, String subjectRef, Instant createdAt, Instant revokedAt) {}
    public record Item(String id, String title, String status, LocalDate dueDate, String modelUse) {}
    public record Projection(String schemaVersion, String subjectRef, Instant generatedAt, boolean complete, List<Item> items) {}

    private long onlyFamily() {
        var ids = jdbc.query("SELECT id FROM families ORDER BY id LIMIT 2", (r,n) -> r.getLong(1));
        if (ids.size() != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "ONE_FAMILY_REQUIRED");
        return ids.getFirst();
    }
    private static String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    @Transactional
    public Issued issue() {
        long family = onlyFamily();
        byte[] bytes = new byte[32]; random.nextBytes(bytes);
        String token = "fos_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String subject = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO locus_credentials(family_id,token_hash,subject_ref) VALUES (?,?,?::uuid)", family, hash(token), subject);
        LOG.info("Locus credential issued for family");
        return new Issued(token, subject);
    }
    public List<Credential> list() {
        long family = onlyFamily();
        return jdbc.query("SELECT id,subject_ref,created_at,revoked_at FROM locus_credentials WHERE family_id=? ORDER BY id", (r,n) -> new Credential(r.getLong(1), r.getString(2), r.getTimestamp(3).toInstant(), r.getTimestamp(4) == null ? null : r.getTimestamp(4).toInstant()), family);
    }
    @Transactional
    public void revoke(long id) {
        int count = jdbc.update("UPDATE locus_credentials SET revoked_at=COALESCE(revoked_at,now()) WHERE id=? AND family_id=?", id, onlyFamily());
        if (count != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        LOG.info("Locus credential revoked");
    }
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public byte[] read(String header, Map<String, String[]> parameters) throws Exception {
        if (header == null || !header.matches("Bearer fos_[A-Za-z0-9_-]{43}")) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if (parameters.size() != 1 || !parameters.containsKey("purpose") || parameters.get("purpose").length != 1) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        String purpose = parameters.get("purpose")[0];
        if (!purpose.equals("display") && !purpose.equals("model")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        long family = onlyFamily();
        var subjects = jdbc.query("SELECT subject_ref FROM locus_credentials WHERE family_id=? AND token_hash=? AND revoked_at IS NULL", (r,n) -> r.getString(1), family, hash(header.substring(7)));
        if (subjects.size() != 1) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if (purpose.equals("model")) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "MODEL_USE_DISABLED");
        var items = jdbc.query("SELECT id,title,due_date FROM family_tasks WHERE family_id=? AND status='pending' ORDER BY id LIMIT 1001", (r,n) -> new Item(Long.toString(r.getLong(1)), r.getString(2), "pending", r.getObject(3, LocalDate.class), "unknown"), family);
        if (items.size() > 1000) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "RESULT_TOO_LARGE");
        byte[] body = json.writeValueAsBytes(new Projection("1.0", subjects.getFirst(), Instant.now(), true, items));
        if (body.length > 1024 * 1024) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "RESULT_TOO_LARGE");
        LOG.info("Locus display projection read");
        return body;
    }
}
