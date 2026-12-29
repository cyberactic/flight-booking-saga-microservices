package com.cyberactic.utils.mapper;

import com.cyberactic.entity.Booking;
import com.cyberactic.response.BookingResponse;

public class EntityToBookingResponseMapper {

    public static BookingResponse map(Booking booking) {
        return new BookingResponse(
                booking.getBookingCode(),
                booking.getStatus() != null ? booking.getStatus().name() : null
        );
    }
}
