package com.cyberactic.common;

public class KafkaConfigProperties {

    public static final String PAYMENT_EVENTS_TOPIC = "payment-events";
    public static final String PAYMENT_EVENTS_CMD_TOPIC = "payment-events-commands";
    public static final String PAYMENT_EVENT_GROUP = "payment-event-group";

    public static final String SEAT_RESERVED_TOPIC = "seat-reserved-topic";
    public static final String SEAT_RESERVED_CMD_TOPIC = "seat-reserved-commands";
    public static final String SEAT_EVENT_GROUP = "seat-event-group";

    public static final String FLIGHT_BOOKING_EVENTS_TOPIC = "flight-booking-events";
    public static final String FLIGHT_BOOKING_GROUP = "flight-booking-group";

    public static final String ORCHESTRATOR_CONSUMER_GROUP = "orchestrator-event-group";

    public static final String PAYMENT_REFUND_CMD_TOPIC = "payment-refund-commands";
    public static final String BOOKING_CANCEL_CMD_TOPIC = "booking-cancel-commands";

    public static final String SEAT_CHANGE_CMD_TOPIC = "seat-change-commands";
    public static final String SEAT_CHANGE_EVENTS_TOPIC = "seat-change-events";

    public static final String FLIGHT_RESCHEDULE_CMD_TOPIC = "flight-reschedule-commands";
    public static final String FLIGHT_RESCHEDULE_EVENTS_TOPIC = "flight-reschedule-events";

    public static final String SEAT_CONFIRM_CMD_TOPIC = "seat-confirm-commands";

}
