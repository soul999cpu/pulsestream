package io.github.soul999cpu.pulsestream;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
@Profile("stack")
class StreamConfig {
    static final String PLAYS = "pulsestream.plays.v1";
    static final String REJECTED = "pulsestream.rejected.v1";

    @Bean
    NewTopic playsTopic() {
        return TopicBuilder.name(PLAYS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic rejectedTopic() {
        return TopicBuilder.name(REJECTED).partitions(1).replicas(1).build();
    }

    @Bean
    DefaultErrorHandler retryUnavailableDependencies() {
        // Malformed records and ID conflicts are handled explicitly by the consumer.
        return new DefaultErrorHandler(new FixedBackOff(1000L, FixedBackOff.UNLIMITED_ATTEMPTS));
    }
}
