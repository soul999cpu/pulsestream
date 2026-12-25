package io.github.soul999cpu.pulsestream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

@ExtendWith(MockitoExtension.class)
class StackPlaysTest {
    private static final PlayEvent EVENT = new PlayEvent("Waves", "e7", "alex");
    private static final String JSON = """
            {"songName":"Waves","playId":"e7","listenerId":"alex"}""";

    @Mock private KafkaTemplate<String, String> kafka;
    @Mock private PlayLedger ledger;
    @Mock private StatsCache cache;
    private final ObjectMapper json = new ObjectMapper();

    private StackPlays service() {
        return new StackPlays(kafka, json, ledger, cache);
    }

    private ConsumerRecord<String, String> delivery(String value) {
        return new ConsumerRecord<>(StreamConfig.PLAYS, 2, 31L, "Waves", value);
    }

    private void acknowledge(String topic) {
        RecordMetadata metadata = new RecordMetadata(new TopicPartition(topic, 2), 31L, 0, 0L, 1, 2);
        SendResult<String, String> result = new SendResult<>(new ProducerRecord<>(topic, "value"), metadata);
        when(kafka.send(eq(topic), anyString(), anyString())).thenReturn(CompletableFuture.completedFuture(result));
    }

    @Test
    void reportsTheActualBrokerLocationAndLeavesCountingToTheConsumer() {
        acknowledge(StreamConfig.PLAYS);
        assertEquals(new PlayService.Receipt("e7", "queued", 2, 31L), service().submit(EVENT));
        verify(kafka).send(StreamConfig.PLAYS, "Waves", JSON);
        verifyNoInteractions(ledger, cache);
    }

    @Test
    void evictsOnlyAfterRecording() {
        service().consume(delivery(JSON));
        InOrder calls = inOrder(ledger, cache);
        calls.verify(ledger).record(EVENT);
        calls.verify(cache).evict("Waves");
    }

    @Test
    void databaseOutagePropagatesForKafkaRedelivery() {
        doThrow(new DataAccessResourceFailureException("offline")).when(ledger).record(EVENT);
        assertThrows(DataAccessResourceFailureException.class, () -> service().consume(delivery(JSON)));
        verifyNoInteractions(kafka, cache);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"{", "null", "{}", "{\"songName\":\"Other\",\"playId\":\"e7\",\"listenerId\":\"alex\"}"})
    void rejectsMalformedMessagesAndWrongPartitionKeys(String value) throws Exception {
        acknowledge(StreamConfig.REJECTED);
        service().consume(delivery(value));
        ArgumentCaptor<String> rejection = ArgumentCaptor.forClass(String.class);
        verify(kafka).send(eq(StreamConfig.REJECTED), eq(StreamConfig.PLAYS + "-2-31"), rejection.capture());
        assertEquals(31L, json.readTree(rejection.getValue()).get("offset").asLong());
        verifyNoInteractions(ledger, cache);
    }

    @Test
    void failedRejectionMustBeRetried() {
        doThrow(new PlayConflict()).when(ledger).record(EVENT);
        when(kafka.send(eq(StreamConfig.REJECTED), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("offline")));
        assertThrows(KafkaException.class, () -> service().consume(delivery(JSON)));
        verifyNoInteractions(cache);
    }

    @Test
    void cacheHitAvoidsDatabaseRead() {
        Optional<SongStats> expected = Optional.of(new SongStats(2, 1));
        when(cache.get("Waves")).thenReturn(expected);
        assertEquals(expected, service().statsFor("Waves"));
        verifyNoInteractions(ledger);
    }

    @Test
    void cacheMissReadsAndFillsFromTheLedger() {
        SongStats expected = new SongStats(2, 1);
        when(ledger.statsFor("Waves")).thenReturn(Optional.of(expected));
        assertEquals(expected, service().statsFor("Waves").orElseThrow());
        verify(cache).put("Waves", expected);
    }
}
