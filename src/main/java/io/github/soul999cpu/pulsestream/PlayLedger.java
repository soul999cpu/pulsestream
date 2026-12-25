package io.github.soul999cpu.pulsestream;

import java.util.Optional;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Profile("stack")
class PlayLedger {
    private final JdbcTemplate db;

    PlayLedger(JdbcTemplate db) {
        this.db = db;
    }

    @Transactional
    public void record(PlayEvent event) {
        int inserted = db.update("""
                INSERT INTO plays (song_name, play_id, listener_id)
                VALUES (?, ?, ?) ON CONFLICT DO NOTHING
                """, event.songName(), event.playId(), event.listenerId());

        if (inserted == 0) {
            String original = db.queryForObject(
                    "SELECT listener_id FROM plays WHERE song_name = ? AND play_id = ?",
                    String.class, event.songName(), event.playId());
            if (!event.listenerId().equals(original)) {
                throw new PlayConflict();
            }
            return;
        }

        int newListener = db.update("""
                INSERT INTO song_listeners (song_name, listener_id)
                VALUES (?, ?) ON CONFLICT DO NOTHING
                """, event.songName(), event.listenerId());

        // The first play always has one listener. Only later plays need the insert result.
        db.update("""
                INSERT INTO song_stats (song_name, total_plays, unique_listeners)
                VALUES (?, 1, 1)
                ON CONFLICT (song_name) DO UPDATE SET
                    total_plays = song_stats.total_plays + 1,
                    unique_listeners = song_stats.unique_listeners + ?
                """, event.songName(), newListener);
    }

    Optional<SongStats> statsFor(String songName) {
        return db.query("SELECT total_plays, unique_listeners FROM song_stats WHERE song_name = ?",
                (row, index) -> new SongStats(row.getLong(1), row.getLong(2)), songName)
                .stream().findFirst();
    }
}
