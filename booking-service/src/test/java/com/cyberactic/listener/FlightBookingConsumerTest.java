package com.cyberactic.listener;

import com.cyberactic.events.BookingCreatedEvent;
import com.cyberactic.service.BookingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class FlightBookingConsumerTest {

    @Mock
    private BookingService bookingService;

    @InjectMocks
    private FlightBookingConsumer consumer;

    @Test
    void processBookingRequest_delegatesToBookingService() {
        BookingCreatedEvent event = new BookingCreatedEvent(
                "BOOK_1", "Basant", "FLIGHT_101", List.of("12A"), 1000, "CONFIRMED"
        );

        consumer.processBookingRequest(event);

        verify(bookingService).processBooking(event);
    }
}
