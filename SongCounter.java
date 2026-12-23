import java.util.HashSet;
import java.util.Set;

public class SongCounter {
    private final String songName;
    private final Set<String> playIds = new HashSet<>();
    private final Set<String> listenerIds = new HashSet<>();

    public SongCounter(String songName) {
        this.songName = songName;
    }

    void recordPlay(String playId, String listenerId) {
        playIds.add(playId);
        listenerIds.add(listenerId);
    }

    public void printStats() {
        System.out.println("Song: " + songName);
        System.out.println("Total plays: " + playIds.size());
        System.out.println("Unique listeners: " + listenerIds.size());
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
