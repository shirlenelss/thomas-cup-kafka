package com.thomascup.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.Instant;

public record TrackingEvent(
        @NotBlank(message = "trackingId is mandatory")
        String trackingId,
        @NotBlank(message = "status is mandatory")
        String status,
        @NotNull(message = "timestamp is mandatory")
        @PastOrPresent(message = "timestamp must be in the past or present")
        Instant timestamp
) {}
