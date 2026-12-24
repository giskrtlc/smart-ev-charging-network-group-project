package com.smartev.charging.messaging;

import com.smartev.charging.domain.OutboxEvent;
import com.smartev.charging.repository.OutboxEventRepository;
import com.smartev.common.events.EventTopology;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Publishes stored events in order and marks them only after the broker confirmed them.
 * Delivery is therefore at-least-once; consumers are idempotent.
 */
@Component
@ConditionalOnProperty(name = "app.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventRepository outbox;
    private final RabbitTemplate rabbitTemplate;

    public OutboxPublisher(OutboxEventRepository outbox, RabbitTemplate rabbitTemplate) {
        this.outbox = outbox;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelayString = "${app.outbox.interval-ms:1000}")
    public void publishPending() {
        for (OutboxEvent event : outbox.findTop50ByPublishedAtIsNullOrderById()) {
            if (!publish(event)) {
                return; // Keep ordering: retry from this event on the next run.
            }
            event.markPublished();
            outbox.save(event);
        }
    }

    private boolean publish(OutboxEvent event) {
        Message message = MessageBuilder.withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setType(event.getRoutingKey())
                .setMessageId("outbox-" + event.getId())
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
        CorrelationData correlation = new CorrelationData(String.valueOf(event.getId()));
        try {
            rabbitTemplate.send(EventTopology.EXCHANGE, event.getRoutingKey(), message, correlation);
            CorrelationData.Confirm confirm = correlation.getFuture().get(5, TimeUnit.SECONDS);
            // "completed" drives billing and must reach a queue. "started" only refreshes live
            // availability, so an unroutable one must not hold back the events behind it.
            boolean unroutable = correlation.getReturned() != null
                    && EventTopology.SESSION_COMPLETED.equals(event.getRoutingKey());
            if (!confirm.isAck() || unroutable) {
                log.warn("Broker did not accept event {} ({})", event.getId(), event.getRoutingKey());
                return false;
            }
            return true;
        } catch (AmqpException | ExecutionException | TimeoutException ex) {
            log.warn("Publishing event {} failed, will retry: {}", event.getId(), ex.getMessage());
            return false;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
