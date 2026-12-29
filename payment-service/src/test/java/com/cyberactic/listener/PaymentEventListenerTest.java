package com.cyberactic.listener;

import com.cyberactic.events.BookingPaymentEvent;
import com.cyberactic.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentEventListenerTest {

    @Mock
    private PaymentService paymentService;

    @InjectMocks
    private PaymentEventListener listener;

    @Test
    void onPaymentEvents_and_handlePaymentRefund_delegateToPaymentService() {
        BookingPaymentEvent event = new BookingPaymentEvent("BOOK_1", "FLIGHT_101", List.of("12A"), false, 1000);

        listener.onPaymentEvents(event);
        verify(paymentService).processPayment(event);

        listener.handlePaymentRefund(event);
        verify(paymentService).refundPayment(event);
    }

    @Test
    void onPaymentEvents_whenExceptionThrown_catchesGracefully() {
        BookingPaymentEvent event = new BookingPaymentEvent("BOOK_ERR", "FLIGHT_101", List.of("12A"), false, 1000);
        doThrow(new RuntimeException("DB error")).when(paymentService).processPayment(event);

        listener.onPaymentEvents(event);

        verify(paymentService).processPayment(event);
    }
}
