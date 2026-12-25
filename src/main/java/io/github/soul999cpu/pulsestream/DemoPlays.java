package io.github.soul999cpu.pulsestream;

import java.util.Optional;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.context.annotation.SessionScope;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("demo")
@SessionScope
class DemoPlays implements PlayService {
    private final PulseStream stream = new PulseStream();
    private int deliveries;

    @Override
    public synchronized Receipt submit(PlayEvent event) {
        if (deliveries >= 500) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "This demo session has reached its limit of 500 messages.");
        }
        deliveries++;
        boolean counted = stream.record(event);
        return new Receipt(event.playId(), counted ? "counted" : "duplicate", null, null);
    }

    @Override
    public synchronized Optional<SongStats> statsFor(String songName) {
        return stream.statsFor(songName);
    }
}
