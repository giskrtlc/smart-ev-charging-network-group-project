package com.smartev.common.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;

import java.io.IOException;

/** Deserialises event payloads; unreadable messages go straight to the dead-letter queue. */
public final class EventReader {

    private EventReader() {
    }

    public static <T> T read(ObjectMapper objectMapper, Message message, Class<T> type) {
        try {
            T event = objectMapper.readValue(message.getBody(), type);
            if (event == null) {
                throw new AmqpRejectAndDontRequeueException("Empty event payload");
            }
            return event;
        } catch (IOException ex) {
            throw new AmqpRejectAndDontRequeueException("Invalid event payload for " + type.getSimpleName(), ex);
        }
    }
}
