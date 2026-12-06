package com.classos.management.branch;

import java.util.UUID;

public record BranchResponse(UUID id, String name, boolean isDefault, String status, long version) {
}
