package com.readnest.admin.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.readnest.admin.dto.AdminAuditLogResponse;
import com.readnest.common.dto.PageResponse;
import com.readnest.user.repository.UserRepository;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AdminAuditService {
    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public AdminAuditService(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void record(
            String actorEmail,
            String action,
            String resourceType,
            String resourceId,
            Map<String, ?> details
    ) {
        String normalizedEmail = actorEmail.trim().toLowerCase();
        UUID actorId = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .map(user -> user.getId())
                .orElse(null);
        jdbcTemplate.update("""
                INSERT INTO admin_audit_log(actor_id, actor_email, action, resource_type, resource_id, details)
                VALUES (?, ?, ?, ?, ?, ?::jsonb)
                """, actorId, normalizedEmail, action, resourceType, resourceId, writeJson(details));
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminAuditLogResponse> list(String search, int page, int size) {
        String normalizedSearch = search == null ? "" : search.trim();
        String like = "%" + normalizedSearch + "%";
        List<AdminAuditLogResponse> entries = jdbcTemplate.query("""
                SELECT id, actor_email, action, resource_type, resource_id, details, created_at
                FROM admin_audit_log
                WHERE (? = '' OR actor_email ILIKE ? OR action ILIKE ? OR resource_type ILIKE ?)
                ORDER BY created_at DESC, id DESC
                LIMIT ? OFFSET ?
                """, this::mapEntry, normalizedSearch, like, like, like, size, (long) page * size);
        Long total = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM admin_audit_log
                WHERE (? = '' OR actor_email ILIKE ? OR action ILIKE ? OR resource_type ILIKE ?)
                """, Long.class, normalizedSearch, like, like, like);
        return PageResponse.from(new PageImpl<>(
                entries,
                PageRequest.of(page, size),
                total == null ? 0 : total
        ));
    }

    private AdminAuditLogResponse mapEntry(ResultSet row, int index) throws SQLException {
        return new AdminAuditLogResponse(
                row.getObject("id", UUID.class),
                row.getString("actor_email"),
                row.getString("action"),
                row.getString("resource_type"),
                row.getString("resource_id"),
                readJson(row.getString("details")),
                row.getTimestamp("created_at").toInstant()
        );
    }

    private String writeJson(Map<String, ?> details) {
        try {
            return objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize audit details.", exception);
        }
    }

    private JsonNode readJson(String details) {
        try {
            return objectMapper.readTree(details);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored audit details contain invalid JSON.", exception);
        }
    }
}
