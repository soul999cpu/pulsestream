CREATE TABLE IF NOT EXISTS plays (
    song_name text NOT NULL,
    play_id text NOT NULL,
    listener_id text NOT NULL,
    PRIMARY KEY (song_name, play_id)
);

CREATE TABLE IF NOT EXISTS song_listeners (
    song_name text NOT NULL,
    listener_id text NOT NULL,
    PRIMARY KEY (song_name, listener_id)
);

CREATE TABLE IF NOT EXISTS song_stats (
    song_name text PRIMARY KEY,
    total_plays bigint NOT NULL,
    unique_listeners bigint NOT NULL,
    CHECK (total_plays >= unique_listeners AND unique_listeners > 0)
);
