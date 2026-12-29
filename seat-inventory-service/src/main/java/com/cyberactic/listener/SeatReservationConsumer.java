package com.cyberactic.listener;

import com.cyberactic.common.KafkaConfigProperties;
import com.cyberactic.events.SeatReservedEvent;
import com.cyberactic.service.SeatInventoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import static com.cyberactic.common.KafkaConfigProperties.SEAT_EVENT_GROUP;
import static com.cyberactic.common.KafkaConfigProperties.SEAT_RESERVED_CMD_TOPIC;

@Component
@Slf4j
@RequiredArgsConstructor
public class SeatReservationConsumer {

    private final SeatInventoryService service;

    @KafkaListener(topics = SEAT_RESERVED_CMD_TOPIC, groupId = SEAT_EVENT_GROUP)
    public void onSeatReserveEvent(SeatReservedEvent event){
        log.info("SeatReserveEventListener:: Consuming seat reserve event");

        if(event.reserved()){
            //book the seat
            service.reserveSeats(event);
            log.info("SeatReserveEventListener:: Seats reserved successfully for bookingId {}", event.bookingId());
        }else{
            //rollback
            service.rollbackSeatReservationOnFailure(event.bookingId());
            log.warn("SeatReserveEventListener:: Seat reservation failed for bookingId {}. Rolling back any locked seats.", event.bookingId());

        }
    }

    @KafkaListener(topics = KafkaConfigProperties.SEAT_CONFIRM_CMD_TOPIC, groupId = "seat-event-group")
    public void consumeSeatConfirmCommand(SeatReservedEvent event) {
        log.info("SeatReservationConsumer:: Consuming seatConfirm command for bookingId: {}", event.bookingId());
        service.confirmSeatReservation(event.bookingId());
    }

}
