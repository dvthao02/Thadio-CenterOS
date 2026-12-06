package com.classos.management.staff;

import java.util.Set;

import com.classos.identity.membership.TenantRole;

import jakarta.validation.constraints.NotEmpty;

public record ChangeMemberRolesRequest(@NotEmpty Set<TenantRole> roles) {
}
