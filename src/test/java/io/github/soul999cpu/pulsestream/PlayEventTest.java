package io.github.soul999cpu.pulsestream;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PlayEventTest {
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void rejectsMissingSongNames(String invalid) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> new PlayEvent(invalid, "e1", "maya"));

        assertTrue(error.getMessage().contains("songName"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void rejectsMissingPlayIds(String invalid) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> new PlayEvent("Midnight", invalid, "maya"));

        assertTrue(error.getMessage().contains("playId"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void rejectsMissingListenerIds(String invalid) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> new PlayEvent("Midnight", "e1", invalid));

        assertTrue(error.getMessage().contains("listenerId"));
    }
}
