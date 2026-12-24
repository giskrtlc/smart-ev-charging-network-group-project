package com.smartev.station.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartev.common.events.ChargingSessionCompletedEvent;
import com.smartev.common.events.ChargingSessionStartedEvent;
import com.smartev.common.events.EventTopology;
import com.smartev.common.messaging.EventReader;
import com.smartev.station.service.StationService;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Keeps the live availability of charging points in step with charging sessions. */
@Component
public class SessionEventListener {

    private final StationService stationService;
    private final ObjectMapper objectMapper;

    public SessionEventListener(StationService stationService, ObjectMapper objectMapper) {
        this.stationService = stationService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = EventTopology.STATION_QUEUE)
    public void onSessionEvent(Message message) {
        // The publisher stores the event type in the AMQP "type" property, which survives dead-lettering,
        // unlike the routing key.
        String type = message.getMessageProperties().getType();
        if (type == null) {
            type = message.getMessageProperties().getReceivedRoutingKey();
        }
        switch (type) {
            case EventTopology.SESSION_STARTED -> {
                var event = EventReader.read(objectMapper, message, ChargingSessionStartedEvent.class);
                stationService.occupy(event.chargingPointId(), event.sessionId());
            }
            case EventTopology.SESSION_COMPLETED -> {
                var event = EventReader.read(objectMapper, message, ChargingSessionCompletedEvent.class);
                stationService.release(event.chargingPointId(), event.sessionId());
            }
            default -> throw new AmqpRejectAndDontRequeueException("Unknown event type: " + type);
        }
    }
}
