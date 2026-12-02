package com.readnest.admin.dto;

import com.readnest.common.security.Role;
import jakarta.validation.constraints.NotNull;

public record AdminUserRoleRequest(@NotNull Role role) {
}
