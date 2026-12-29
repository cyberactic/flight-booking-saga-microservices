package com.cyberactic.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;
import java.util.List;

public record BookingRequest(
        String reservationId,

        @NotBlank(message = "flightId is required")
        String flightId,

        @NotEmpty(message = "At least one seatId must be selected")
        List<String> seatIds,

        @NotBlank(message = "userId is required")
        String userId,

        Instant timestamp,

        @PositiveOrZero(message = "amount cannot be negative")
        long amount
) {}
