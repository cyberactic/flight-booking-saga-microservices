package com.cyberactic.events;

import java.util.List;

public record BookingPaymentEvent(
        String bookingId,
        String flightId,
        List<String> seatIds,
        boolean paymentCompleted,
        long amount
) {}
