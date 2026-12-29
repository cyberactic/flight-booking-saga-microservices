package com.cyberactic.events;

import java.util.List;

public record SeatReservedCommands(
        String bookingId,
        String flightId,
        List<String> seatIds,
        boolean reserved,
        long amount
) {}
