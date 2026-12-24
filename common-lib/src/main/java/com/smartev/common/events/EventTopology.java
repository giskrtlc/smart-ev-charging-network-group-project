package com.smartev.common.events;

/** Names of the RabbitMQ topology shared by publisher and consumers. */
public final class EventTopology {

    public static final String EXCHANGE = "ev.charging";
    public static final String DEAD_LETTER_EXCHANGE = "ev.charging.dlx";

    public static final String SESSION_STARTED = "charging.session.started";
    public static final String SESSION_COMPLETED = "charging.session.completed";

    public static final String BILLING_QUEUE = "billing.charging-session-completed";
    public static final String RESERVATION_QUEUE = "reservation.charging-session-completed";
    public static final String STATION_QUEUE = "station.charging-session-events";

    public static final String DLQ_SUFFIX = ".dlq";

    private EventTopology() {
    }
}
