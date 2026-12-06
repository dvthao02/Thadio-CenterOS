package com.classos.management.classroom;

import jakarta.validation.constraints.NotNull;

public record ChangeClassStatusRequest(@NotNull ClassStatus target) {
}
