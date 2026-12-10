package com.lakshya.backend.dto;

import jakarta.validation.constraints.NotBlank;

public record SubmitCodeRequest(@NotBlank String language, @NotBlank String sourceCode) {}
