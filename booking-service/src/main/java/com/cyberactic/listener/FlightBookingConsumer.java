package com.cyberactic.listener;

import com.cyberactic.events.BookingCreatedEvent;
import com.cyberactic.service.BookingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import static com.cyberactic.common.KafkaConfigProperties.FLIGHT_BOOKING_EVENTS_TOPIC;
import static com.cyberactic.common.KafkaConfigProperties.FLIGHT_BOOKING_GROUP;

@Component
@Slf4j
@RequiredArgsConstructor
public class FlightBookingConsumer {


    private final BookingService service;

    @KafkaListener(topics = FLIGHT_BOOKING_EVENTS_TOPIC, groupId = FLIGHT_BOOKING_GROUP)
    public void processBookingRequest(BookingCreatedEvent event){
        try {
            log.info("BookingListener:: Consuming booking event for id : {}", event.bookingId());
            service.processBooking(event);
        } catch (Exception e) {
            log.error("BookingListener:: Error while processing booking event for id : {}", event.bookingId(), e);
        }
    }
}
