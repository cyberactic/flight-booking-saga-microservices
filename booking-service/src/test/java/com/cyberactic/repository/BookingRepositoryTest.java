package com.cyberactic.repository;

import com.cyberactic.entity.Booking;
import com.cyberactic.utils.enums.BookingStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class BookingRepositoryTest {

    @Autowired
    private BookingRepository bookingRepository;

    @Test
    void findByBookingCodeAndUserId_returnsSavedBookings() {
        Booking booking = new Booking();
        booking.setBookingCode("BOOK_777");
        booking.setFlightId("FLIGHT_101");
        booking.setUserId("Basant");
        booking.setSeatIds(List.of("12A", "12B"));
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setCreatedAt(Instant.now());
        booking.setAmount(1000);

        bookingRepository.save(booking);

        Booking byCode = bookingRepository.findByBookingCode("BOOK_777");
        assertNotNull(byCode);
        assertEquals(BookingStatus.CONFIRMED, byCode.getStatus());
        assertEquals(2, byCode.getSeatIds().size());

        List<Booking> byUser = bookingRepository.findByUserIdOrderByCreatedAtDesc("Basant");
        assertEquals(1, byUser.size());
        assertEquals("BOOK_777", byUser.get(0).getBookingCode());
    }
}
