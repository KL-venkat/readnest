package com.readnest.admin.dto;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

public record AdminAuditLogResponse(
        UUID id,
        String actorEmail,
        String action,
        String resourceType,
        String resourceId,
        JsonNode details,
        Instant createdAt
) {
}
