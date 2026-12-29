package com.cyberactic.service;

import com.cyberactic.entity.Payment;
import com.cyberactic.events.BookingPaymentEvent;
import com.cyberactic.producer.PaymentEventsProducer;
import com.cyberactic.repository.PaymentRepository;
import com.cyberactic.utils.enums.PaymentStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentEventsProducer eventsProducer;

    @InjectMocks
    private PaymentService paymentService;

    @Test
    void processPayment_whenAmountWithinLimit_savesCompletedAndPublishesSuccess() {
        BookingPaymentEvent event = new BookingPaymentEvent("BOOK_101", "FLIGHT_101", List.of("12A"), false, 1000);
        when(paymentRepository.findByBookingCode("BOOK_101")).thenReturn(Optional.empty());

        paymentService.processPayment(event);

        ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(paymentCaptor.capture());

        Payment saved = paymentCaptor.getValue();
        assertEquals("BOOK_101", saved.getBookingCode());
        assertEquals(PaymentStatus.COMPLETED, saved.getStatus());
        assertNotNull(saved.getTransactionId());
        verify(eventsProducer).publishPaymentSuccessEvent(event);
        verify(eventsProducer, never()).publishPaymentFailureEvent(any());
    }

    @Test
    void processPayment_whenAmountExceedsLimit_savesFailedAndPublishesFailure() {
        BookingPaymentEvent event = new BookingPaymentEvent("BOOK_102", "FLIGHT_101", List.of("12B"), false, 3000);
        when(paymentRepository.findByBookingCode("BOOK_102")).thenReturn(Optional.empty());

        paymentService.processPayment(event);

        ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(paymentCaptor.capture());

        assertEquals(PaymentStatus.FAILED, paymentCaptor.getValue().getStatus());
        verify(eventsProducer).publishPaymentFailureEvent(event);
        verify(eventsProducer, never()).publishPaymentSuccessEvent(any());
    }

    @Test
    void processPayment_whenDuplicateBookingCode_skipsChargingAgain() {
        BookingPaymentEvent event = new BookingPaymentEvent("BOOK_101", "FLIGHT_101", List.of("12A"), false, 1000);
        Payment existing = Payment.builder().bookingCode("BOOK_101").status(PaymentStatus.COMPLETED).build();
        when(paymentRepository.findByBookingCode("BOOK_101")).thenReturn(Optional.of(existing));

        paymentService.processPayment(event);

        verify(paymentRepository, never()).save(any());
        verifyNoInteractions(eventsProducer);
    }

    @Test
    void refundPayment_whenCompleted_updatesToRefundedAndNotifiesOrchestrator() {
        BookingPaymentEvent event = new BookingPaymentEvent("BOOK_101", "FLIGHT_101", List.of("12A"), false, 1000);
        Payment completed = Payment.builder()
                .bookingCode("BOOK_101")
                .transactionId("TXN-12345678")
                .status(PaymentStatus.COMPLETED)
                .amount(1000)
                .build();
        when(paymentRepository.findByBookingCode("BOOK_101")).thenReturn(Optional.of(completed));

        paymentService.refundPayment(event);

        assertEquals(PaymentStatus.REFUNDED, completed.getStatus());
        verify(paymentRepository).save(completed);
        verify(eventsProducer).publishPaymentFailureEvent(event);
    }

    @Test
    void refundPayment_whenNoCompletedPaymentFound_doesNothing() {
        BookingPaymentEvent event = new BookingPaymentEvent("BOOK_999", "FLIGHT_101", List.of("12A"), false, 1000);
        when(paymentRepository.findByBookingCode("BOOK_999")).thenReturn(Optional.empty());

        paymentService.refundPayment(event);

        verify(paymentRepository, never()).save(any());
        verifyNoInteractions(eventsProducer);
    }

}
