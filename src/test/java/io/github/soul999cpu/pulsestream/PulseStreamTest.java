package io.github.soul999cpu.pulsestream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PulseStreamTest {
    private final PulseStream stream = new PulseStream();

    @Test
    void retryWithASeparateEventObjectCountsOnlyOnce() {
        stream.processPlay(new PlayEvent("Waves", "e7", "alex"));
        stream.processPlay(new PlayEvent("Waves", "e7", "alex"));

        assertEquals(new SongStats(1, 1), stream.statsFor("Waves").orElseThrow());
    }

    @Test
    void sameListenerCanPlayASongAgain() {
        stream.processPlay("Waves", "e6", "alex");
        stream.processPlay("Waves", "e7", "alex");

        assertEquals(new SongStats(2, 1), stream.statsFor("Waves").orElseThrow());
    }

    @Test
    void bothInputFormsShareTheSameCounter() {
        stream.processPlay(new PlayEvent("Midnight", "e1", "maya"));
        stream.processPlay("Midnight", "e2", "chris");
        stream.processPlay("Midnight", "e1", "maya");

        assertEquals(new SongStats(2, 2), stream.statsFor("Midnight").orElseThrow());
    }

    @Test
    void interleavedSongsHaveIndependentPlayIdsAndAudiences() {
        stream.processPlay("Midnight", "e1", "maya");
        stream.processPlay("Sunrise", "e1", "chris");
        stream.processPlay("Midnight", "e2", "chris");

        assertEquals(new SongStats(2, 2), stream.statsFor("Midnight").orElseThrow());
        assertEquals(new SongStats(1, 1), stream.statsFor("Sunrise").orElseThrow());
    }

    @Test
    void conflictingRetryPreservesTheFirstListenerAndAllowsLaterPlays() {
        stream.processPlay("Waves", "e7", "alex");

        assertThrows(IllegalArgumentException.class,
                () -> stream.processPlay("Waves", "e7", "maya"));
        assertEquals(new SongStats(1, 1), stream.statsFor("Waves").orElseThrow());

        stream.processPlay("Waves", "e7", "alex");
        stream.processPlay("Waves", "e8", "maya");
        assertEquals(new SongStats(2, 2), stream.statsFor("Waves").orElseThrow());
    }

    @Test
    void invalidInputDoesNotCreateAnEmptySongOrReserveAPlayId() {
        assertThrows(IllegalArgumentException.class,
                () -> stream.processPlay("Waves", "e7", " "));
        assertTrue(stream.statsFor("Waves").isEmpty());

        stream.processPlay("Waves", "e7", "alex");
        assertEquals(new SongStats(1, 1), stream.statsFor("Waves").orElseThrow());
    }

    @Test
    void rejectsAMissingEvent() {
        assertThrows(IllegalArgumentException.class, () -> stream.processPlay(null));
    }
}
