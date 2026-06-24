package com.familyos.auth;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(@NotBlank String password) {}
