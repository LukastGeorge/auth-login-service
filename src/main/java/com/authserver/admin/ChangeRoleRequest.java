package com.authserver.admin;

import com.authserver.user.Role;
import jakarta.validation.constraints.NotNull;

record ChangeRoleRequest(@NotNull(message = "Thiếu vai trò") Role role) {}
