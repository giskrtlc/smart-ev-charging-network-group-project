package com.smartev.reservation.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartev.common.events.ChargingSessionCompletedEvent;
import com.smartev.common.events.EventTopology;
import com.smartev.common.messaging.EventReader;
import com.smartev.reservation.service.ReservationService;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Marks a reservation as COMPLETED once its charging session has ended. */
@Component
public class SessionCompletedListener {

    private final ReservationService service;
    private final ObjectMapper objectMapper;

    public SessionCompletedListener(ReservationService service, ObjectMapper objectMapper) {
        this.service = service;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = EventTopology.RESERVATION_QUEUE)
    public void onSessionCompleted(Message message) {
        var event = EventReader.read(objectMapper, message, ChargingSessionCompletedEvent.class);
        service.complete(event.reservationId());
    }
}
