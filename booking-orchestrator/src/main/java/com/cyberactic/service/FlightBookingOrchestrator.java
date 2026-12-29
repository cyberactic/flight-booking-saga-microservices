package com.cyberactic.service;

import com.cyberactic.common.KafkaConfigProperties;
import com.cyberactic.events.*;
import com.cyberactic.request.BookingRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

import static com.cyberactic.common.KafkaConfigProperties.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class FlightBookingOrchestrator {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public String createBooking(BookingRequest request) {

        String bookingId = generateBookingId();

        // Send/publish booking-created event -> to booking-service
        BookingCreatedEvent bookingCreatedEvent = buildBookingCreateEvents(request, bookingId);
        kafkaTemplate.send(FLIGHT_BOOKING_EVENTS_TOPIC, bookingId, bookingCreatedEvent);
        log.info("FlightBookingOrchestrator:: Published bookingCreated event for bookingId: {}", bookingId);

        // Prepare and send/publish seat-reserve request -> to Seat-inventory-service
        SeatReservedEvent seatReserveRequest = new SeatReservedEvent(bookingId, request.flightId(), request.seatIds(), true, request.amount());
        kafkaTemplate.send(KafkaConfigProperties.SEAT_RESERVED_CMD_TOPIC, bookingId, seatReserveRequest);
        log.info("FlightBookingOrchestrator:: Published seatReserve request for bookingId: {}", bookingId);

        return bookingId;
    }

    // Step 1 of Scenario 3: Send ONLY the Refund command first
    public void cancelAndRefundBooking(String bookingId, String flightId, List<String> seatIds, long amount) {
        log.info("FlightBookingOrchestrator:: Initiating Scenario 3 sequential compensation for bookingId: {}", bookingId);

        BookingPaymentEvent refundEvent = new BookingPaymentEvent(bookingId, flightId, seatIds, false, amount);
        kafkaTemplate.send(PAYMENT_REFUND_CMD_TOPIC, bookingId, refundEvent);
        log.info("Orchestrator published Refund command to Payment-Service for bookingId: {}", bookingId);
    }

    @KafkaListener(topics = SEAT_RESERVED_TOPIC, groupId = ORCHESTRATOR_CONSUMER_GROUP)
    public void onSeatReserve(SeatReservedEvent event) {
        log.info("FlightBookingOrchestrator:: Consuming seatReserved event for bookingId: {}", event.bookingId());

        if (event.reserved()) {
            sendPaymentRequest(event);
            log.info("Orchestrator published BookingPaymentEvent (request) to {}", "Payment-Service");
        } else {
            sendRollbackToBookingService(event);
            log.info("Orchestrator published BookingCreatedEvent (FAILED) to {}", "Booking-Service");
        }
    }

    @KafkaListener(topics = PAYMENT_EVENTS_TOPIC, groupId = ORCHESTRATOR_CONSUMER_GROUP)
    public void onPaymentStatus(BookingPaymentEvent event) {
        log.info("FlightBookingOrchestrator:: Consuming payment event for bookingId: {}", event.bookingId());
        if (event.paymentCompleted()) {
            // 1. Update booking status to CONFIRMED
            confirmBookingStatus(event);
            log.info("Orchestrator published BookingCreatedEvent (CONFIRMED)");

            // 2. Promote seats from LOCKED -> RESERVED in seat-inventory-service
            SeatReservedEvent confirmSeatEvent = new SeatReservedEvent(
                    event.bookingId(), event.flightId(), event.seatIds(), true, event.amount()
            );
            kafkaTemplate.send(SEAT_CONFIRM_CMD_TOPIC, event.bookingId(), confirmSeatEvent);
            log.info("Orchestrator published Seat Confirm command (LOCKED -> RESERVED) for bookingId: {}", event.bookingId());
        } else {
            // Send rollback cmd to seat inventory service
            SeatReservedEvent seatFailureEvent = new SeatReservedEvent(
                    event.bookingId(), event.flightId(), event.seatIds(), false, event.amount()
            );
            kafkaTemplate.send(SEAT_RESERVED_CMD_TOPIC, event.bookingId(), seatFailureEvent);
            log.info("Orchestrator published SeatReservedEvent (release/failed) to Seat-Service");
        }
    }

    public void changeSeats(String bookingId, String flightId, List<String> newSeatIds, long fareDifference) {
        log.info("FlightBookingOrchestrator:: Starting seat change Saga for bookingId: {}", bookingId);
        SeatChangeEvent cmd = new SeatChangeEvent(bookingId, flightId, newSeatIds, fareDifference, true);
        kafkaTemplate.send(SEAT_CHANGE_CMD_TOPIC, bookingId, cmd);
    }

    @KafkaListener(topics = SEAT_CHANGE_EVENTS_TOPIC, groupId = ORCHESTRATOR_CONSUMER_GROUP)
    public void onSeatChangeReply(SeatChangeEvent event) {
        if (!event.success()) {
            log.warn("Orchestrator:: Seat change aborted for bookingId: {} (new seats unavailable)", event.bookingId());
            return;
        }

        // If no upgrade fee (same cabin swap), finalize immediately by releasing old seats
        if (event.fareDifference() <= 0) {
            kafkaTemplate.send(SEAT_CHANGE_CMD_TOPIC, event.bookingId(),
                    new SeatChangeEvent(event.bookingId(), event.flightId(), event.newSeatIds(), 0, false));
            log.info("Orchestrator:: Same-cabin seat swap finalized for bookingId: {}", event.bookingId());
        } else {
            // Charge upgrade difference via Payment Service
            kafkaTemplate.send(PAYMENT_EVENTS_CMD_TOPIC, event.bookingId(),
                    new BookingPaymentEvent(event.bookingId(), event.flightId(), event.newSeatIds(), false, event.fareDifference()));
            log.info("Orchestrator:: Requested upgrade payment of ${} for bookingId: {}", event.fareDifference(), event.bookingId());
        }
    }

    public void rescheduleFlight(String bookingId, String newFlightId, List<String> newSeatIds, long fareDifference) {
        log.info("FlightBookingOrchestrator:: Starting flight reschedule Saga for bookingId: {} -> {}", bookingId, newFlightId);
        FlightRescheduleEvent cmd = new FlightRescheduleEvent(bookingId, newFlightId, newSeatIds, fareDifference, true);
        kafkaTemplate.send(FLIGHT_RESCHEDULE_CMD_TOPIC, bookingId, cmd);
    }

    @KafkaListener(topics = FLIGHT_RESCHEDULE_EVENTS_TOPIC, groupId = ORCHESTRATOR_CONSUMER_GROUP)
    public void onFlightRescheduleReply(FlightRescheduleEvent event) {
        if (!event.success()) {
            log.warn("Orchestrator:: Flight reschedule aborted for bookingId: {} (target seats unavailable)", event.bookingId());
            return;
        }

        if (event.fareDifference() <= 0) {
            // Release old flight seats immediately when there is no fare difference
            kafkaTemplate.send(FLIGHT_RESCHEDULE_CMD_TOPIC, event.bookingId(),
                    new FlightRescheduleEvent(event.bookingId(), event.newFlightId(), event.newSeatIds(), 0, false));
            log.info("Orchestrator:: Flight reschedule finalized for bookingId: {}", event.bookingId());
        } else {
            // Charge fare difference via Payment Service
            kafkaTemplate.send(PAYMENT_EVENTS_CMD_TOPIC, event.bookingId(),
                    new BookingPaymentEvent(event.bookingId(), event.newFlightId(), event.newSeatIds(), false, event.fareDifference()));
            log.info("Orchestrator:: Requested reschedule fee of ${} for bookingId: {}", event.fareDifference(), event.bookingId());
        }
    }



    private void confirmBookingStatus(BookingPaymentEvent event) {
        BookingCreatedEvent bookingSuccessEvent = new BookingCreatedEvent(
                event.bookingId(),
                null,
                event.flightId(),
                event.seatIds(),
                event.amount(),
                "CONFIRMED"
        );
        kafkaTemplate.send(FLIGHT_BOOKING_EVENTS_TOPIC, event.bookingId(), bookingSuccessEvent);
    }

    private void sendRollbackToBookingService(SeatReservedEvent event) {
        BookingCreatedEvent bookingFailureEvent = new BookingCreatedEvent(
                event.bookingId(),
                null,
                event.flightId(),
                event.seatIds(),
                event.amount(),
                "FAILED"
        );
        kafkaTemplate.send(FLIGHT_BOOKING_EVENTS_TOPIC, event.bookingId(), bookingFailureEvent);
    }

    private void sendPaymentRequest(SeatReservedEvent event) {
        BookingPaymentEvent paymentEvent = new BookingPaymentEvent(event.bookingId(), event.flightId(), event.seatIds(), false, event.amount());
        kafkaTemplate.send(PAYMENT_EVENTS_CMD_TOPIC, event.bookingId(), paymentEvent);
    }

    private static BookingCreatedEvent buildBookingCreateEvents(BookingRequest request, String bookingId) {
        return new BookingCreatedEvent(
                bookingId,
                request.userId(),
                request.flightId(),
                request.seatIds(),
                request.amount(),
                "PENDING"
        );
    }

    private String generateBookingId() {
        return UUID.randomUUID().toString().split("-")[0];
    }
}
