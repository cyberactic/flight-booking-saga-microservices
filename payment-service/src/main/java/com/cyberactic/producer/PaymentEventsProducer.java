package com.cyberactic.producer;

import com.cyberactic.common.KafkaConfigProperties;
import com.cyberactic.events.BookingPaymentEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class PaymentEventsProducer {

    private KafkaTemplate<String, Object> template;

    public PaymentEventsProducer(KafkaTemplate<String, Object> template) {
        this.template = template;
    }

    public void publishPaymentSuccessEvent(BookingPaymentEvent event) {
        log.info("Publishing payment success event ...");
        BookingPaymentEvent paymentEvent = new BookingPaymentEvent(event.bookingId(), event.flightId(), event.seatIds(), true, event.amount());
        template
                .send(KafkaConfigProperties.PAYMENT_EVENTS_TOPIC, event.bookingId(), paymentEvent);
    }

    public void publishPaymentFailureEvent(BookingPaymentEvent event) {
        log.info("Publishing payment failure event ...");
        BookingPaymentEvent paymentEvent = new BookingPaymentEvent(event.bookingId(), event.flightId(), event.seatIds(), false, event.amount());
        template
                .send(KafkaConfigProperties.PAYMENT_EVENTS_TOPIC, event.bookingId(), paymentEvent);
    }
}
