package io.github.soul999cpu.pulsestream;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class SongCounter {
    private final String songName;
    private final Map<String, String> listenerByPlayId = new HashMap<>();
    private final Set<String> listenerIds = new HashSet<>();

    public SongCounter(String songName) {
        PlayEvent.requireText("songName", songName);
        this.songName = songName;
    }

    void recordPlay(String playId, String listenerId) {
        recordPlay(new PlayEvent(songName, playId, listenerId));
    }

    void recordPlay(PlayEvent event) {
        if (!songName.equals(event.songName())) {
            throw new IllegalArgumentException("The play belongs to a different song");
        }

        String originalListener = listenerByPlayId.putIfAbsent(event.playId(), event.listenerId());
        if (originalListener == null) {
            listenerIds.add(event.listenerId());
        } else if (!originalListener.equals(event.listenerId())) {
            throw new IllegalArgumentException("This playId already belongs to another listener for this song");
        }
    }

    SongStats stats() {
        return new SongStats(listenerByPlayId.size(), listenerIds.size());
    }

    public void printStats() {
        SongStats current = stats();
        System.out.println("Song: " + songName);
        System.out.println("Total plays: " + current.totalPlays());
        System.out.println("Unique listeners: " + current.uniqueListeners());
        System.out.println();
    }

    public static void main(String[] args) {
        SongCounter midnight = new SongCounter("Midnight");
        SongCounter sunrise = new SongCounter("Sunrise");

        midnight.recordPlay("e1", "maya");
        midnight.recordPlay("e2", "maya");
        midnight.recordPlay("e3", "maya");
        midnight.recordPlay("e4", "chris");
        sunrise.recordPlay("e5", "maya");

        midnight.printStats();
        sunrise.printStats();
    }
}
