package com.smartev.billing.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartev.billing.service.InvoiceService;
import com.smartev.common.events.ChargingSessionCompletedEvent;
import com.smartev.common.events.EventTopology;
import com.smartev.common.messaging.EventReader;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class ChargingSessionCompletedListener {

    private final InvoiceService invoiceService;
    private final ObjectMapper objectMapper;

    public ChargingSessionCompletedListener(InvoiceService invoiceService, ObjectMapper objectMapper) {
        this.invoiceService = invoiceService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = EventTopology.BILLING_QUEUE)
    public void onSessionCompleted(Message message) {
        invoiceService.createFrom(EventReader.read(objectMapper, message, ChargingSessionCompletedEvent.class));
    }
}
