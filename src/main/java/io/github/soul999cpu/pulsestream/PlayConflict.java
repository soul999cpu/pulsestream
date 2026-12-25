package io.github.soul999cpu.pulsestream;

final class PlayConflict extends IllegalArgumentException {
    PlayConflict() {
        super("This playId already belongs to another listener for this song");
    }
}
