package io.github.soul999cpu.pulsestream;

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
    }
}
