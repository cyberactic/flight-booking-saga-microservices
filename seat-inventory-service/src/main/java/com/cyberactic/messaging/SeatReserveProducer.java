package com.cyberactic.messaging;

import com.cyberactic.common.KafkaConfigProperties;
import com.cyberactic.events.FlightRescheduleEvent;
import com.cyberactic.events.SeatChangeEvent;
import com.cyberactic.events.SeatReservedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
public class SeatReserveProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void publishSeatReserveEvents(SeatReservedEvent event) {
        log.info("SeatReserveProducer:: Publishing seatReserved event for bookingId: {}", event.bookingId());
        kafkaTemplate.send(KafkaConfigProperties.SEAT_RESERVED_TOPIC, event.bookingId(), event);
    }

    public void publishSeatChangeEvent(SeatChangeEvent event) {
        log.info("SeatReserveProducer:: Publishing seatChange event for bookingId: {}", event.bookingId());
        kafkaTemplate.send(KafkaConfigProperties.SEAT_CHANGE_EVENTS_TOPIC, event.bookingId(), event);
    }

    public void publishRescheduleEvent(FlightRescheduleEvent event) {
        log.info("SeatReserveProducer:: Publishing flightReschedule event for bookingId: {}", event.bookingId());
        kafkaTemplate.send(KafkaConfigProperties.FLIGHT_RESCHEDULE_EVENTS_TOPIC, event.bookingId(), event);
    }
}
