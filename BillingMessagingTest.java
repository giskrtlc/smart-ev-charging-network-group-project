package com.smartev.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartev.billing.repository.InvoiceRepository;
import com.smartev.common.events.ChargingSessionCompletedEvent;
import com.smartev.common.events.EventTopology;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Consumer behaviour against a real broker: idempotency and dead-lettering. */
@SpringBootTest(properties = {
        "spring.rabbitmq.listener.simple.auto-startup=true",
        "spring.rabbitmq.listener.simple.retry.initial-interval=100ms"})
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class BillingMessagingTest {

    @Container
    @ServiceConnection
    static final RabbitMQContainer RABBIT = new RabbitMQContainer("rabbitmq:4.1-management-alpine");

    @Autowired
    RabbitTemplate rabbitTemplate;
    @Autowired
    InvoiceRepository repository;
    @Autowired
    ObjectMapper objectMapper;

    private void publish(byte[] body) {
        rabbitTemplate.send(EventTopology.EXCHANGE, EventTopology.SESSION_COMPLETED,
                new Message(body, new MessageProperties()));
    }

    @Test
    void redeliveredEventCreatesOneInvoiceAndPoisonMessagesReachTheDeadLetterQueue() throws Exception {
        UUID sessionId = UUID.randomUUID();
        byte[] event = objectMapper.writeValueAsBytes(new ChargingSessionCompletedEvent(sessionId,
                UUID.randomUUID(), UUID.randomUUID(), 1L, "Test", Instant.now(), Instant.now(), 60,
                new BigDecimal("2.000"), new BigDecimal("10.00"), "TRY"));

        publish(event);
        publish(event);
        publish("not json".getBytes(StandardCharsets.UTF_8));

        // The poison message is last in the queue, so reaching the DLQ means both events were handled.
        String deadLetterQueue = EventTopology.BILLING_QUEUE + EventTopology.DLQ_SUFFIX;
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            Message dead = rabbitTemplate.receive(deadLetterQueue);
            assertThat(dead).isNotNull();
            assertThat(new String(dead.getBody(), StandardCharsets.UTF_8)).isEqualTo("not json");
        });
        assertThat(repository.findAll()).singleElement()
                .satisfies(invoice -> {
                    assertThat(invoice.getSessionId()).isEqualTo(sessionId);
                    assertThat(invoice.getAmount()).isEqualByComparingTo("20.00");
                });
    }
}
