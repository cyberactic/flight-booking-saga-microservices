package com.cyberactic.events;

import java.util.List;

public record FlightRescheduleEvent(
        String bookingId,
        String newFlightId,
        List<String> newSeatIds,
        long fareDifference,
        boolean success
) {}
