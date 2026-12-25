package io.github.soul999cpu.pulsestream;

import java.util.Optional;

interface PlayService {
    record Receipt(String playId, String status, Integer partition, Long offset) {}

    Receipt submit(PlayEvent event);

    Optional<SongStats> statsFor(String songName);
}
