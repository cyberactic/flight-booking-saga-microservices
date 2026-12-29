package com.cyberactic.service;

import com.cyberactic.entity.SeatInventory;
import com.cyberactic.events.FlightRescheduleEvent;
import com.cyberactic.events.SeatChangeEvent;
import com.cyberactic.events.SeatReservedEvent;
import com.cyberactic.messaging.SeatReserveProducer;
import com.cyberactic.repository.SeatInventoryRepository;
import com.cyberactic.utils.enums.CabinClass;
import com.cyberactic.utils.enums.SeatStatus;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SeatInventoryServiceTest {

    @Mock
    private SeatInventoryRepository seatInventoryRepository;

    @Mock
    private SeatReserveProducer seatReserveProducer;

    private SimpleMeterRegistry meterRegistry;

    @InjectMocks
    private SeatInventoryService seatInventoryService;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        seatInventoryService = new SeatInventoryService(seatInventoryRepository, seatReserveProducer, meterRegistry);
    }

    @Test
    void reserveSeats_whenAllAvailable_locksSeatsAndPublishesSuccess() {
        SeatInventory s1 = SeatInventory.builder().flightId("FLIGHT_101").seatNumber("12A").status(SeatStatus.AVAILABLE).build();
        SeatInventory s2 = SeatInventory.builder().flightId("FLIGHT_101").seatNumber("12B").status(SeatStatus.AVAILABLE).build();
        SeatReservedEvent event = new SeatReservedEvent("BOOK_1", "FLIGHT_101", List.of("12A", "12B"), true, 1000);

        when(seatInventoryRepository.findByFlightIdAndSeatNumberIn("FLIGHT_101", List.of("12A", "12B")))
                .thenReturn(List.of(s1, s2));

        seatInventoryService.reserveSeats(event);

        assertEquals(SeatStatus.LOCKED, s1.getStatus());
        assertEquals("BOOK_1", s1.getCurrentBookingId());
        assertEquals(SeatStatus.LOCKED, s2.getStatus());
        verify(seatInventoryRepository).saveAll(List.of(s1, s2));
        verify(seatReserveProducer).publishSeatReserveEvents(
                new SeatReservedEvent("BOOK_1", "FLIGHT_101", List.of("12A", "12B"), true, 1000)
        );
    }

    @Test
    void reserveSeats_whenSeatMissingOrAlreadyLocked_publishesFailureWithoutSaving() {
        SeatInventory s1 = SeatInventory.builder().flightId("FLIGHT_101").seatNumber("12A").status(SeatStatus.LOCKED).build();
        SeatReservedEvent event = new SeatReservedEvent("BOOK_2", "FLIGHT_101", List.of("12A", "12B"), true, 1000);

        when(seatInventoryRepository.findByFlightIdAndSeatNumberIn("FLIGHT_101", List.of("12A", "12B")))
                .thenReturn(List.of(s1)); // Only 1 of 2 found, and it's LOCKED

        seatInventoryService.reserveSeats(event);

        verify(seatInventoryRepository, never()).saveAll(any());
        verify(seatReserveProducer).publishSeatReserveEvents(
                new SeatReservedEvent("BOOK_2", "FLIGHT_101", List.of("12A", "12B"), false, 1000)
        );
    }

    @Test
    void confirmSeatReservation_promotesLockedSeatsToReserved() {
        SeatInventory s1 = SeatInventory.builder().flightId("FLIGHT_101").seatNumber("12A").status(SeatStatus.LOCKED).currentBookingId("BOOK_1").build();
        when(seatInventoryRepository.findByCurrentBookingId("BOOK_1")).thenReturn(List.of(s1));

        seatInventoryService.confirmSeatReservation("BOOK_1");

        assertEquals(SeatStatus.RESERVED, s1.getStatus());
        verify(seatInventoryRepository).saveAll(List.of(s1));
    }

    @Test
    void rollbackSeatReservationOnFailure_releasesSeatsToAvailable() {
        SeatInventory s1 = SeatInventory.builder().flightId("FLIGHT_101").seatNumber("12A").status(SeatStatus.LOCKED).currentBookingId("BOOK_1").build();
        when(seatInventoryRepository.findByCurrentBookingId("BOOK_1")).thenReturn(List.of(s1));

        seatInventoryService.rollbackSeatReservationOnFailure("BOOK_1");

        assertEquals(SeatStatus.AVAILABLE, s1.getStatus());
        assertNull(s1.getCurrentBookingId());
        verify(seatInventoryRepository).saveAll(List.of(s1));
        verify(seatReserveProducer).publishSeatReserveEvents(any(SeatReservedEvent.class));
    }

    @Test
    void releaseExpiredSeatLocks_releasesExpiredSeatsAndNotifiesOrchestrator() {
        SeatInventory expired = SeatInventory.builder()
                .flightId("FLIGHT_101")
                .seatNumber("12C")
                .cabinClass(CabinClass.ECONOMY)
                .status(SeatStatus.LOCKED)
                .currentBookingId("BOOK_EXPIRED")
                .lastUpdated(LocalDateTime.now().minusMinutes(5))
                .build();

        when(seatInventoryRepository.findByStatusAndLastUpdatedBefore(eq(SeatStatus.LOCKED), any(LocalDateTime.class)))
                .thenReturn(List.of(expired));

        seatInventoryService.releaseExpiredSeatLocks();

        assertEquals(SeatStatus.AVAILABLE, expired.getStatus());
        assertNull(expired.getCurrentBookingId());
        verify(seatInventoryRepository).saveAll(List.of(expired));
        verify(seatReserveProducer).publishSeatReserveEvents(
                new SeatReservedEvent("BOOK_EXPIRED", "FLIGHT_101", List.of("12C"), false, 0)
        );
    }

    @Test
    void releaseExpiredSeatLocks_releasesExpiredSeatsAfter10MinutesAndNotifiesOrchestrator() {
        SeatInventory expired = SeatInventory.builder()
                .flightId("FLIGHT_101")
                .seatNumber("12C")
                .cabinClass(CabinClass.ECONOMY)
                .status(SeatStatus.LOCKED)
                .currentBookingId("BOOK_EXPIRED")
                .lastUpdated(LocalDateTime.now().minusMinutes(11))
                .build();

        LocalDateTime beforeCall = LocalDateTime.now().minusMinutes(10);
        when(seatInventoryRepository.findByStatusAndLastUpdatedBefore(eq(SeatStatus.LOCKED), any(LocalDateTime.class)))
                .thenReturn(List.of(expired));

        seatInventoryService.releaseExpiredSeatLocks();
        LocalDateTime afterCall = LocalDateTime.now().minusMinutes(10);

        // Verify the cutoff passed to the repository is ~10 minutes ago
        org.mockito.ArgumentCaptor<LocalDateTime> cutoffCaptor = org.mockito.ArgumentCaptor.forClass(LocalDateTime.class);
        verify(seatInventoryRepository).findByStatusAndLastUpdatedBefore(eq(SeatStatus.LOCKED), cutoffCaptor.capture());
        LocalDateTime capturedCutoff = cutoffCaptor.getValue();
        assertFalse(capturedCutoff.isBefore(beforeCall.minusSeconds(1)));
        assertFalse(capturedCutoff.isAfter(afterCall.plusSeconds(1)));

        // Verify seat state reset & Kafka event published
        assertEquals(SeatStatus.AVAILABLE, expired.getStatus());
        assertNull(expired.getCurrentBookingId());
        verify(seatInventoryRepository).saveAll(List.of(expired));
        verify(seatReserveProducer).publishSeatReserveEvents(
                new SeatReservedEvent("BOOK_EXPIRED", "FLIGHT_101", List.of("12C"), false, 0)
        );
    }

    @Test
    void releaseExpiredSeatLocks_whenNoSeatsExpired_doesNothing() {
        when(seatInventoryRepository.findByStatusAndLastUpdatedBefore(eq(SeatStatus.LOCKED), any(LocalDateTime.class)))
                .thenReturn(List.of());

        seatInventoryService.releaseExpiredSeatLocks();

        verify(seatInventoryRepository, never()).saveAll(any());
        verify(seatReserveProducer, never()).publishSeatReserveEvents(any());
    }

    @Test
    void releaseExpiredSeatLocks_releasesExpiredSeatsAfter10MinutesAndIncrementsMetric() {
        SeatInventory expired1 = SeatInventory.builder()
                .flightId("FLIGHT_101").seatNumber("12C").cabinClass(CabinClass.ECONOMY)
                .status(SeatStatus.LOCKED).currentBookingId("BOOK_EXPIRED")
                .lastUpdated(LocalDateTime.now().minusMinutes(11)).build();
        SeatInventory expired2 = SeatInventory.builder()
                .flightId("FLIGHT_101").seatNumber("12D").cabinClass(CabinClass.ECONOMY)
                .status(SeatStatus.LOCKED).currentBookingId("BOOK_EXPIRED")
                .lastUpdated(LocalDateTime.now().minusMinutes(12)).build();

        when(seatInventoryRepository.findByStatusAndLastUpdatedBefore(eq(SeatStatus.LOCKED), any(LocalDateTime.class)))
                .thenReturn(List.of(expired1, expired2));

        seatInventoryService.releaseExpiredSeatLocks();

        assertEquals(SeatStatus.AVAILABLE, expired1.getStatus());
        assertNull(expired1.getCurrentBookingId());
        assertEquals(2.0, meterRegistry.counter("seats.expired", "flight", "FLIGHT_101").count());
        verify(seatReserveProducer).publishSeatReserveEvents(
                new SeatReservedEvent("BOOK_EXPIRED", "FLIGHT_101", List.of("12C", "12D"), false, 0)
        );
    }

    @Test
    void lockNewSeatsForChange_whenAvailable_locksAndPublishesSuccess() {
        SeatInventory s1 = SeatInventory.builder().flightId("FLIGHT_101").seatNumber("4A").status(SeatStatus.AVAILABLE).build();
        SeatChangeEvent event = new SeatChangeEvent("BOOK_1", "FLIGHT_101", List.of("4A"), 250, true);

        when(seatInventoryRepository.findByFlightIdAndSeatNumberIn("FLIGHT_101", List.of("4A"))).thenReturn(List.of(s1));

        seatInventoryService.lockNewSeatsForChange(event);

        assertEquals(SeatStatus.LOCKED, s1.getStatus());
        verify(seatReserveProducer).publishSeatChangeEvent(
                new SeatChangeEvent("BOOK_1", "FLIGHT_101", List.of("4A"), 250, true)
        );
    }

    @Test
    void lockNewFlightSeats_whenAvailable_locksAndPublishesSuccess() {
        SeatInventory s1 = SeatInventory.builder().flightId("FLIGHT_202").seatNumber("1A").status(SeatStatus.AVAILABLE).build();
        FlightRescheduleEvent event = new FlightRescheduleEvent("BOOK_1", "FLIGHT_202", List.of("1A"), 500, true);

        when(seatInventoryRepository.findByFlightIdAndSeatNumberIn("FLIGHT_202", List.of("1A"))).thenReturn(List.of(s1));

        seatInventoryService.lockNewFlightSeats(event);

        assertEquals(SeatStatus.LOCKED, s1.getStatus());
        verify(seatReserveProducer).publishRescheduleEvent(
                new FlightRescheduleEvent("BOOK_1", "FLIGHT_202", List.of("1A"), 500, true)
        );
    }
}

