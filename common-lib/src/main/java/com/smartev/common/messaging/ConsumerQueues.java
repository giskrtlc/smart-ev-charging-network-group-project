package com.smartev.common.messaging;

import com.smartev.common.events.EventTopology;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;

/** Declares a durable consumer queue together with its dead-letter queue. */
public final class ConsumerQueues {

    private ConsumerQueues() {
    }

    public static Declarables withDeadLetter(String queueName, String... routingKeys) {
        TopicExchange exchange = new TopicExchange(EventTopology.EXCHANGE, true, false);
        DirectExchange deadLetterExchange = new DirectExchange(EventTopology.DEAD_LETTER_EXCHANGE, true, false);
        Queue queue = QueueBuilder.durable(queueName)
                .deadLetterExchange(EventTopology.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(queueName)
                .build();
        Queue deadLetterQueue = QueueBuilder.durable(queueName + EventTopology.DLQ_SUFFIX).build();

        java.util.List<org.springframework.amqp.core.Declarable> declarables = new java.util.ArrayList<>();
        declarables.add(exchange);
        declarables.add(deadLetterExchange);
        declarables.add(queue);
        declarables.add(deadLetterQueue);
        declarables.add(BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(queueName));
        for (String routingKey : routingKeys) {
            declarables.add(BindingBuilder.bind(queue).to(exchange).with(routingKey));
        }
        return new Declarables(declarables);
    }
}
