package com.cyberactic.listener;

import com.cyberactic.events.SeatReservedEvent;
import com.cyberactic.service.SeatInventoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SeatReservationConsumerTest {

    @Mock
    private SeatInventoryService service;

    @InjectMocks
    private SeatReservationConsumer consumer;

    @Test
    void onSeatReserveEvent_whenReservedTrue_callsReserveSeats() {
        SeatReservedEvent reserveEvent = new SeatReservedEvent("BOOK_1", "FLIGHT_101", List.of("12A"), true, 1000);

        consumer.onSeatReserveEvent(reserveEvent);

        verify(service).reserveSeats(reserveEvent);
    }

    @Test
    void onSeatReserveEvent_whenReservedFalse_callsRollbackSeatReservation() {
        SeatReservedEvent rollbackEvent = new SeatReservedEvent("BOOK_1", "FLIGHT_101", List.of("12A"), false, 1000);

        consumer.onSeatReserveEvent(rollbackEvent);

        verify(service).rollbackSeatReservationOnFailure("BOOK_1");
    }

    @Test
    void consumeSeatConfirmCommand_callsConfirmSeatReservation() {
        SeatReservedEvent confirmEvent = new SeatReservedEvent("BOOK_1", "FLIGHT_101", List.of("12A"), true, 1000);

        consumer.consumeSeatConfirmCommand(confirmEvent);

        verify(service).confirmSeatReservation("BOOK_1");
    }
}
