package com.cyberactic.service;

import com.cyberactic.entity.Payment;
import com.cyberactic.events.BookingPaymentEvent;
import com.cyberactic.exception.PaymentServiceException;
import com.cyberactic.producer.PaymentEventsProducer;
import com.cyberactic.repository.PaymentRepository;
import com.cyberactic.utils.enums.PaymentStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentEventsProducer eventsProducer;

    @Transactional
    public void processPayment(BookingPaymentEvent event) {
        log.info("Processing payment event for bookingId: {}", event.bookingId());
        try {
            // 1. Idempotency check: skip if this bookingId was already processed
            Optional<Payment> existing = paymentRepository.findByBookingCode(event.bookingId());
            if (existing.isPresent()) {
                log.warn("Payment already exists for bookingId: {} with status: {}",
                        event.bookingId(), existing.get().getStatus());
                return;
            }

            // 2. Simulate payment failure scenario (amount > 2000)
            if (event.amount() > 2000) {
                log.info("Payment amount exceeds limit for bookingId: {}", event.bookingId());

                Payment failedPayment = Payment.builder()
                        .bookingCode(event.bookingId())
                        .amount(event.amount())
                        .status(PaymentStatus.FAILED)
                        .failureReason("Payment amount exceeds limit (> 2000)")
                        .build();
                paymentRepository.save(failedPayment);

                eventsProducer.publishPaymentFailureEvent(event);
            } else {
                String transactionId = "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

                Payment completedPayment = Payment.builder()
                        .bookingCode(event.bookingId())
                        .transactionId(transactionId)
                        .amount(event.amount())
                        .status(PaymentStatus.COMPLETED)
                        .build();
                paymentRepository.save(completedPayment);

                eventsProducer.publishPaymentSuccessEvent(event);
                log.info("✅ Payment successful for bookingId: {} | transactionId: {}", event.bookingId(), transactionId);
            }

        } catch (Exception e) {
            log.error("❌ Payment failed for bookingId: {}. Reason: {}", event.bookingId(), e.getMessage());
            throw new PaymentServiceException("Payment processing failed for bookingId: " + event.bookingId());
        }
    }

    @Transactional
    public void refundPayment(BookingPaymentEvent event) {
        log.info("Processing refund event for bookingId: {}", event.bookingId());
        paymentRepository.findByBookingCode(event.bookingId()).ifPresentOrElse(payment -> {
            if (payment.getStatus() == PaymentStatus.REFUNDED) {
                log.warn("Payment already refunded for bookingId: {}", event.bookingId());
                return;
            }

            if (payment.getStatus() == PaymentStatus.COMPLETED) {
                payment.setStatus(PaymentStatus.REFUNDED);
                paymentRepository.save(payment);
                log.info("🔄 Payment REFUNDED for bookingId: {} | original txn: {}",
                        event.bookingId(), payment.getTransactionId());

                // Notify orchestrator that refund succeeded so it triggers seat release next
                eventsProducer.publishPaymentFailureEvent(event);
            } else {
                log.warn("Cannot refund payment in status {} for bookingId: {}",
                        payment.getStatus(), event.bookingId());
            }
        }, () -> log.warn("No payment record found to refund for bookingId: {}", event.bookingId()));
    }

    public Optional<Payment> getPaymentByBookingCode(String bookingCode) {
        log.info("PaymentService:: Fetching payment receipt for bookingCode: {}", bookingCode);
        return paymentRepository.findByBookingCode(bookingCode);
    }

}
