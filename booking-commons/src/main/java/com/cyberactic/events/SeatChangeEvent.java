package com.cyberactic.events;

import java.util.List;

public record SeatChangeEvent(
        String bookingId,
        String flightId,
        List<String> newSeatIds,
        long fareDifference,
        boolean success
) {}
