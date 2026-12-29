package com.cyberactic.service;

import com.cyberactic.events.BookingCreatedEvent;
import com.cyberactic.events.BookingPaymentEvent;
import com.cyberactic.events.FlightRescheduleEvent;
import com.cyberactic.events.SeatChangeEvent;
import com.cyberactic.events.SeatReservedEvent;
import com.cyberactic.request.BookingRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.List;

import static com.cyberactic.common.KafkaConfigProperties.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FlightBookingOrchestratorTest {

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @InjectMocks
    private FlightBookingOrchestrator orchestrator;

    @Test
    void createBooking_publishesPendingBookingAndSeatReserveCommand() {
        BookingRequest request = new BookingRequest(
                null, "FLIGHT_101", List.of("12A", "12B"), "Basant", Instant.now(), 1000
        );

        String bookingId = orchestrator.createBooking(request);

        assertNotNull(bookingId);

        ArgumentCaptor<BookingCreatedEvent> bookingCaptor = ArgumentCaptor.forClass(BookingCreatedEvent.class);
        verify(kafkaTemplate).send(eq(FLIGHT_BOOKING_EVENTS_TOPIC), eq(bookingId), bookingCaptor.capture());
        assertEquals("PENDING", bookingCaptor.getValue().status());
        assertEquals("FLIGHT_101", bookingCaptor.getValue().flightId());

        ArgumentCaptor<SeatReservedEvent> seatCaptor = ArgumentCaptor.forClass(SeatReservedEvent.class);
        verify(kafkaTemplate).send(eq(SEAT_RESERVED_CMD_TOPIC), eq(bookingId), seatCaptor.capture());
        assertTrue(seatCaptor.getValue().reserved());
        assertEquals(List.of("12A", "12B"), seatCaptor.getValue().seatIds());
    }

    @Test
    void onSeatReserve_whenReservedTrue_sendsPaymentRequest() {
        SeatReservedEvent event = new SeatReservedEvent("BOOK_1", "FLIGHT_101", List.of("12A"), true, 1000);

        orchestrator.onSeatReserve(event);

        ArgumentCaptor<BookingPaymentEvent> paymentCaptor = ArgumentCaptor.forClass(BookingPaymentEvent.class);
        verify(kafkaTemplate).send(eq(PAYMENT_EVENTS_CMD_TOPIC), eq("BOOK_1"), paymentCaptor.capture());
        assertEquals(1000, paymentCaptor.getValue().amount());
        assertFalse(paymentCaptor.getValue().paymentCompleted());
    }

    @Test
    void onSeatReserve_whenReservedFalse_publishesFailedBookingEvent() {
        SeatReservedEvent event = new SeatReservedEvent("BOOK_1", "FLIGHT_101", List.of("12A"), false, 1000);

        orchestrator.onSeatReserve(event);

        ArgumentCaptor<BookingCreatedEvent> bookingCaptor = ArgumentCaptor.forClass(BookingCreatedEvent.class);
        verify(kafkaTemplate).send(eq(FLIGHT_BOOKING_EVENTS_TOPIC), eq("BOOK_1"), bookingCaptor.capture());
        assertEquals("FAILED", bookingCaptor.getValue().status());
    }

    @Test
    void onPaymentStatus_whenCompletedTrue_confirmsBookingAndPromotesSeatsToReserved() {
        BookingPaymentEvent event = new BookingPaymentEvent("BOOK_1", "FLIGHT_101", List.of("12A"), true, 1000);

        orchestrator.onPaymentStatus(event);

        ArgumentCaptor<BookingCreatedEvent> bookingCaptor = ArgumentCaptor.forClass(BookingCreatedEvent.class);
        verify(kafkaTemplate).send(eq(FLIGHT_BOOKING_EVENTS_TOPIC), eq("BOOK_1"), bookingCaptor.capture());
        assertEquals("CONFIRMED", bookingCaptor.getValue().status());

        ArgumentCaptor<SeatReservedEvent> seatConfirmCaptor = ArgumentCaptor.forClass(SeatReservedEvent.class);
        verify(kafkaTemplate).send(eq(SEAT_CONFIRM_CMD_TOPIC), eq("BOOK_1"), seatConfirmCaptor.capture());
        assertTrue(seatConfirmCaptor.getValue().reserved());
    }

    @Test
    void onPaymentStatus_whenCompletedFalse_sendsSeatRollbackCommand() {
        BookingPaymentEvent event = new BookingPaymentEvent("BOOK_1", "FLIGHT_101", List.of("12A"), false, 3000);

        orchestrator.onPaymentStatus(event);

        ArgumentCaptor<SeatReservedEvent> seatCaptor = ArgumentCaptor.forClass(SeatReservedEvent.class);
        verify(kafkaTemplate).send(eq(SEAT_RESERVED_CMD_TOPIC), eq("BOOK_1"), seatCaptor.capture());
        assertFalse(seatCaptor.getValue().reserved());
    }

    @Test
    void cancelAndRefundBooking_publishesSequentialRefundCommandFirst() {
        orchestrator.cancelAndRefundBooking("BOOK_1", "FLIGHT_101", List.of("12A"), 1000);

        ArgumentCaptor<BookingPaymentEvent> refundCaptor = ArgumentCaptor.forClass(BookingPaymentEvent.class);
        verify(kafkaTemplate).send(eq(PAYMENT_REFUND_CMD_TOPIC), eq("BOOK_1"), refundCaptor.capture());
        assertEquals(1000, refundCaptor.getValue().amount());
        verifyNoMoreInteractions(kafkaTemplate);
    }

    @Test
    void changeSeats_and_rescheduleFlight_publishCommandsToCorrectTopics() {
        orchestrator.changeSeats("BOOK_1", "FLIGHT_101", List.of("2B"), 300);
        verify(kafkaTemplate).send(eq(SEAT_CHANGE_CMD_TOPIC), eq("BOOK_1"), any(SeatChangeEvent.class));

        orchestrator.rescheduleFlight("BOOK_1", "FLIGHT_202", List.of("14A"), 200);
        verify(kafkaTemplate).send(eq(FLIGHT_RESCHEDULE_CMD_TOPIC), eq("BOOK_1"), any(FlightRescheduleEvent.class));
    }
}
