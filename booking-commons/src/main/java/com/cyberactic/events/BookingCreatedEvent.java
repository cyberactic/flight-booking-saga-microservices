package com.cyberactic.events;

import java.util.List;

public record BookingCreatedEvent(
        String bookingId,
        String userId,
        String flightId,
        List<String> seatIds,
        long amount,
        String status
) {}
