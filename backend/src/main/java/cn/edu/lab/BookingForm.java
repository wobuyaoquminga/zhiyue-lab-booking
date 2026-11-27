package cn.edu.lab;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record BookingForm(
    @Positive long labId,
    @NotNull LocalDate date,
    @NotBlank String slot,
    @Positive int people,
    @NotBlank @Pattern(regexp = "[0-9+ -]{7,24}") String phone,
    @NotBlank @Size(max = 500) String purpose
) {}
