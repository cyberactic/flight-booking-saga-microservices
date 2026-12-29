package com.cyberactic.utils.mapper;

import com.cyberactic.entity.Booking;
import com.cyberactic.events.BookingCreatedEvent;
import com.cyberactic.request.BookingRequest;
import com.cyberactic.utils.enums.BookingStatus;

import java.time.Instant;
import java.util.UUID;

public class BookingRequestToEntityMapper {

    public static Booking map(BookingRequest request) {
        var reservationCode = UUID.randomUUID().toString().split("-")[0];
        Booking booking = new Booking();
        booking.setFlightId(request.flightId());
        booking.setBookingCode(reservationCode);
        booking.setSeatIds(request.seatIds());
        booking.setUserId(request.userId());
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setCreatedAt(Instant.now());
        booking.setAmount(request.amount());
        return booking;
    }

    public static Booking mapEvents(BookingCreatedEvent request) {
        Booking booking = new Booking();
        booking.setFlightId(request.flightId());
        booking.setBookingCode(request.bookingId());
        booking.setSeatIds(request.seatIds());
        booking.setUserId(request.userId());
        booking.setStatus(BookingStatus.valueOf(request.status().toUpperCase()));
        booking.setCreatedAt(Instant.now());
        booking.setAmount(request.amount());
        return booking;
    }
}
