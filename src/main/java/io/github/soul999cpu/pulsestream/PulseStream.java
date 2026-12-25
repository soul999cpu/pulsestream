package io.github.soul999cpu.pulsestream;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class PulseStream {
    private final Map<String, SongCounter> songs = new HashMap<>();

    public void processPlay(PlayEvent event) {
        record(event);
    }

    boolean record(PlayEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("A play event is required");
        }

        SongCounter counter = songs.computeIfAbsent(event.songName(), SongCounter::new);
        return counter.recordPlay(event);
    }

    public void processPlay(String songName, String playId, String listenerId) {
        processPlay(new PlayEvent(songName, playId, listenerId));
    }

    public Optional<SongStats> statsFor(String songName) {
        PlayEvent.requireText("songName", songName);
        return Optional.ofNullable(songs.get(songName)).map(SongCounter::stats);
    }

    public void printAllStats() {
        for (SongCounter counter : songs.values()) {
            counter.printStats();
        }
    }

    public static void main(String[] args) {
        PulseStream stream = new PulseStream();

        PlayEvent event1 = new PlayEvent("Midnight", "e1", "maya");
        PlayEvent event2 = new PlayEvent("Midnight", "e2", "maya");
        PlayEvent event3 = new PlayEvent("Midnight", "e3", "maya");
        PlayEvent event4 = new PlayEvent("Midnight", "e4", "chris");
        PlayEvent event5 = new PlayEvent("Sunrise", "e5", "maya");
        PlayEvent event6 = new PlayEvent("Waves", "e6", "alex");
        PlayEvent event7 = new PlayEvent("Waves", "e7", "alex");

        stream.processPlay(event1);
        stream.processPlay(event2);
        stream.processPlay(event3);
        stream.processPlay(event4);
        stream.processPlay(event5);
        stream.processPlay(event6);
        stream.processPlay(event7);

        // Simulate a network retry.
        stream.processPlay(event7);

        stream.printAllStats();
    }
}
