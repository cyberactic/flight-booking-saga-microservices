package com.cyberactic.listener;

import com.cyberactic.events.BookingPaymentEvent;
import com.cyberactic.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import static com.cyberactic.common.KafkaConfigProperties.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentEventListener {

    private final PaymentService paymentService;

    @KafkaListener(topics = PAYMENT_EVENTS_CMD_TOPIC, groupId = PAYMENT_EVENT_GROUP)
    public void onPaymentEvents(BookingPaymentEvent event) {
        try {
            log.info("PaymentEventListener:: Processing payment event for bookingId: {}", event.bookingId());
            paymentService.processPayment(event);
        } catch (Exception e) {
            log.error("Error processing payment event for bookingId {}: {}", event.bookingId(), e.getMessage());
        }
    }

    @KafkaListener(topics = PAYMENT_REFUND_CMD_TOPIC, groupId = PAYMENT_EVENT_GROUP)
    public void handlePaymentRefund(BookingPaymentEvent event) {
        try {
            log.info("PaymentEventListener:: Processing refund event for bookingId: {}", event.bookingId());
            paymentService.refundPayment(event);
        } catch (Exception e) {
            log.error("Error processing refund event for bookingId {}: {}", event.bookingId(), e.getMessage());
        }
    }
}
