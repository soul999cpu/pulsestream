package io.github.soul999cpu.pulsestream;

import java.nio.charset.StandardCharsets;

public record PlayEvent(String songName, String playId, String listenerId) {
    public PlayEvent {
        requireText("songName", songName);
        requireText("playId", playId);
        requireText("listenerId", listenerId);
    }

    static void requireText(String field, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must contain text");
        }
        if (value.length() > 160 || value.indexOf(0) >= 0 || !StandardCharsets.UTF_8.newEncoder().canEncode(value)) {
            throw new IllegalArgumentException(field + " must be valid text of at most 160 characters without NUL");
        }
    }
}
