package io.github.soul999cpu.pulsestream;

import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@Profile("stack")
class StackPlays implements PlayService {
    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper json;
    private final PlayLedger ledger;
    private final StatsCache cache;

    StackPlays(KafkaTemplate<String, String> kafka, ObjectMapper json, PlayLedger ledger, StatsCache cache) {
        this.kafka = kafka;
        this.json = json;
        this.ledger = ledger;
        this.cache = cache;
    }

    @Override
    public Receipt submit(PlayEvent event) {
        RecordMetadata result = publish(StreamConfig.PLAYS, event.songName(), event);
        return new Receipt(event.playId(), "queued", result.partition(), result.offset());
    }

    @KafkaListener(topics = StreamConfig.PLAYS, groupId = "pulsestream-projector-v1")
    public void consume(ConsumerRecord<String, String> message) {
        PlayEvent event;
        try {
            event = json.readValue(message.value(), PlayEvent.class);
        } catch (JsonProcessingException | IllegalArgumentException ex) {
            reject(message, "invalid_event");
            return;
        }
        if (event == null || !event.songName().equals(message.key())) {
            reject(message, "invalid_key_or_event");
            return;
        }
        try {
            ledger.record(event);
        } catch (PlayConflict ex) {
            reject(message, "listener_conflict");
            return;
        }
        // The transaction has committed. A replay also repairs a missed eviction.
        cache.evict(event.songName());
    }

    private record Rejection(String reason, String topic, int partition, long offset) {}

    private void reject(ConsumerRecord<String, String> message, String reason) {
        // Wait for the broker before letting the consumer advance past this record.
        publish(StreamConfig.REJECTED, message.topic() + "-" + message.partition() + "-" + message.offset(),
                new Rejection(reason, message.topic(), message.partition(), message.offset()));
    }

    private RecordMetadata publish(String topic, String key, Object payload) {
        try {
            String value = json.writeValueAsString(payload);
            return kafka.send(topic, key, value).get(12, TimeUnit.SECONDS).getRecordMetadata();
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot encode event", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new org.springframework.kafka.KafkaException("Interrupted while publishing", ex);
        } catch (ExecutionException | TimeoutException ex) {
            throw new org.springframework.kafka.KafkaException("Broker acknowledgement unavailable", ex);
        }
    }

    @Override
    public Optional<SongStats> statsFor(String songName) {
        return cache.get(songName).or(() -> {
            Optional<SongStats> stats = ledger.statsFor(songName);
            stats.ifPresent(value -> cache.put(songName, value));
            return stats;
        });
    }
}
