package com.cyberactic.service;

import com.cyberactic.entity.Booking;
import com.cyberactic.events.BookingCreatedEvent;
import com.cyberactic.events.FlightRescheduleEvent;
import com.cyberactic.events.SeatChangeEvent;
import com.cyberactic.repository.BookingRepository;
import com.cyberactic.utils.enums.BookingStatus;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    private SimpleMeterRegistry meterRegistry;

    private BookingService bookingService;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        bookingService = new BookingService(bookingRepository, meterRegistry);
    }

    @Test
    void processBooking_whenNewBooking_createsPendingBooking() {
        BookingCreatedEvent event = new BookingCreatedEvent(
                "BOOK_101", "Basant", "FLIGHT_101", List.of("12A", "12B"), 1000, "PENDING"
        );
        when(bookingRepository.findByBookingCode("BOOK_101")).thenReturn(null);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        bookingService.processBooking(event);

        ArgumentCaptor<Booking> captor = ArgumentCaptor.forClass(Booking.class);
        verify(bookingRepository).save(captor.capture());

        Booking saved = captor.getValue();
        assertNull(saved.getId()); // Ensures JPA persist() is triggered instead of merge()
        assertEquals("BOOK_101", saved.getBookingCode());
        assertEquals("FLIGHT_101", saved.getFlightId());
        assertEquals(BookingStatus.PENDING, saved.getStatus());
        assertEquals(1.0, meterRegistry.counter("bookings.created", "flight", "FLIGHT_101").count());
    }

    @Test
    void processBooking_whenPendingConfirmed_updatesStatusToConfirmed() {
        Booking existing = new Booking();
        existing.setId(1L);
        existing.setBookingCode("BOOK_101");
        existing.setFlightId("FLIGHT_101");
        existing.setStatus(BookingStatus.PENDING);

        BookingCreatedEvent confirmEvent = new BookingCreatedEvent(
                "BOOK_101", null, "FLIGHT_101", List.of("12A"), 1000, "CONFIRMED"
        );
        when(bookingRepository.findByBookingCode("BOOK_101")).thenReturn(existing);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        bookingService.processBooking(confirmEvent);

        assertEquals(BookingStatus.CONFIRMED, existing.getStatus());
        assertEquals(1.0, meterRegistry.counter("bookings.confirmed", "flight", "FLIGHT_101").count());
        verify(bookingRepository).save(existing);
    }

    @Test
    void processBooking_whenConfirmedReceivesRollback_marksCancelledInsteadOfFailed() {
        Booking confirmed = new Booking();
        confirmed.setId(1L);
        confirmed.setBookingCode("BOOK_101");
        confirmed.setFlightId("FLIGHT_101");
        confirmed.setStatus(BookingStatus.CONFIRMED);

        BookingCreatedEvent rollbackEvent = new BookingCreatedEvent(
                "BOOK_101", null, "FLIGHT_101", List.of("12A"), 1000, "FAILED"
        );
        when(bookingRepository.findByBookingCode("BOOK_101")).thenReturn(confirmed);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        bookingService.processBooking(rollbackEvent);

        assertEquals(BookingStatus.CANCELLED, confirmed.getStatus());
        assertEquals(1.0, meterRegistry.counter("bookings.cancelled", "flight", "FLIGHT_101").count());
        verify(bookingRepository).save(confirmed);
    }

    @Test
    void updateBookingSeats_updatesSeatIdsAndAddsFareDifference() {
        Booking existing = new Booking();
        existing.setBookingCode("BOOK_101");
        existing.setSeatIds(new ArrayList<>(List.of("12A")));
        existing.setAmount(1000);

        SeatChangeEvent event = new SeatChangeEvent("BOOK_101", "FLIGHT_101", List.of("2B"), 300, true);
        when(bookingRepository.findByBookingCode("BOOK_101")).thenReturn(existing);

        bookingService.updateBookingSeats(event);

        assertEquals(List.of("2B"), existing.getSeatIds());
        assertEquals(1300, existing.getAmount());
        verify(bookingRepository).save(existing);
    }

    @Test
    void rescheduleBooking_updatesFlightSeatsAndAmount() {
        Booking existing = new Booking();
        existing.setBookingCode("BOOK_101");
        existing.setFlightId("FLIGHT_101");
        existing.setSeatIds(new ArrayList<>(List.of("12A")));
        existing.setAmount(1000);

        FlightRescheduleEvent event = new FlightRescheduleEvent("BOOK_101", "FLIGHT_202", List.of("14A"), 200, true);
        when(bookingRepository.findByBookingCode("BOOK_101")).thenReturn(existing);

        bookingService.rescheduleBooking(event);

        assertEquals("FLIGHT_202", existing.getFlightId());
        assertEquals(List.of("14A"), existing.getSeatIds());
        assertEquals(1200, existing.getAmount());
        verify(bookingRepository).save(existing);
    }
}
