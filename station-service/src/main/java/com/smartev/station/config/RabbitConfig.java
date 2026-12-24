package com.smartev.station.config;

import com.smartev.common.events.EventTopology;
import com.smartev.common.messaging.ConsumerQueues;
import org.springframework.amqp.core.Declarables;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    @Bean
    Declarables stationQueue() {
        return ConsumerQueues.withDeadLetter(EventTopology.STATION_QUEUE,
                EventTopology.SESSION_STARTED, EventTopology.SESSION_COMPLETED);
    }
}
