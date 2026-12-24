package com.smartev.charging.messaging;

import com.smartev.charging.domain.OutboxEvent;
import com.smartev.charging.repository.OutboxEventRepository;
import com.smartev.common.events.EventTopology;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.net.ConnectException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    @Mock
    OutboxEventRepository repository;
    @Mock
    RabbitTemplate rabbitTemplate;
    @InjectMocks
    OutboxPublisher publisher;

    private final OutboxEvent event = new OutboxEvent(EventTopology.SESSION_COMPLETED, "{}");

    @Test
    void marksEventPublishedAfterBrokerAck() {
        when(repository.findTop50ByPublishedAtIsNullOrderById()).thenReturn(List.of(event));
        doAnswer(invocation -> {
            invocation.<CorrelationData>getArgument(3).getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).send(anyString(), anyString(), any(Message.class), any(CorrelationData.class));

        publisher.publishPending();

        assertThat(event.getPublishedAt()).isNotNull();
        verify(repository).save(event);
    }

    @Test
    void keepsEventForLaterWhenBrokerIsDown() {
        when(repository.findTop50ByPublishedAtIsNullOrderById()).thenReturn(List.of(event));
        doThrow(new AmqpConnectException(new ConnectException("refused")))
                .when(rabbitTemplate).send(anyString(), anyString(), any(Message.class), any(CorrelationData.class));

        publisher.publishPending();

        assertThat(event.getPublishedAt()).isNull();
        verify(repository, never()).save(any());
    }
}
