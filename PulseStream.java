import java.util.HashMap;
import java.util.Map;

public class PulseStream {
    private final Map<String, SongCounter> songs = new HashMap<>();

    public void processPlay(String songName, String playId, String listenerId) {
        SongCounter counter = songs.get(songName);

        if (counter == null) {
            counter = new SongCounter(songName);
            songs.put(songName, counter);
        }

        counter.recordPlay(playId, listenerId);
    }

    public void printAllStats() {
        for (SongCounter counter : songs.values()) {
            counter.printStats();
        }
    }

    public static void main(String[] args) {
        PulseStream stream = new PulseStream();

        stream.processPlay("Midnight", "e1", "maya");
        stream.processPlay("Midnight", "e2", "maya");
        stream.processPlay("Midnight", "e3", "maya");
        stream.processPlay("Midnight", "e4", "chris");

        stream.processPlay("Sunrise", "e5", "maya");

        stream.processPlay("Waves", "e6", "alex");
        stream.processPlay("Waves", "e7", "alex");

        stream.printAllStats();
    }
}
