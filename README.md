# PulseStream

PulseStream is a Java prototype that counts plays and unique listeners for each song as play events arrive. If a music app retries a message, the same play can arrive twice. PulseStream counts it once. When the listener plays the song again, a new play ID increases the play count.

## Run the demo

Use JDK 17 or newer with `javac` and `java` on your path. The demo uses only the Java standard library.

Run both commands from the repository root.

```sh
javac PlayEvent.java SongCounter.java PulseStream.java
java PulseStream
```

You can also open [PulseStream.java](PulseStream.java) in VS Code and select **Run** above `main`.

The demo delivers eight messages for seven distinct plays. The output lists the following totals in any order.

| Song | Plays | Unique listeners |
| --- | ---: | ---: |
| Midnight | 4 | 2 |
| Sunrise | 1 | 1 |
| Waves | 2 | 1 |

## Play events and retries

[PlayEvent](PlayEvent.java) is an immutable Java record. It groups the song title, play ID and listener ID in one message.

```java
PulseStream stream = new PulseStream();
PlayEvent event = new PlayEvent("Waves", "e7", "alex");
stream.processPlay(event);
```

Alex plays *Waves* twice, with IDs `e6` and `e7`. The demo delivers `e7` a second time to simulate a retry. To compare a retry with a new play, replace the final call under the retry comment with one of these calls, then recompile and run.

| Final call | What happened | Waves plays | Waves listeners |
| --- | --- | ---: | ---: |
| `stream.processPlay(event7);` | The app retries Alex's second play | 2 | 1 |
| `stream.processPlay("Waves", "e8", "alex");` | Alex plays the song again | 3 | 1 |
| `stream.processPlay("Waves", "e8", "maya");` | Maya plays the song for the first time | 3 | 2 |

The first case demonstrates idempotency within one run. Replaying the same event leaves both counts unchanged.

## Validation

Both forms of `processPlay` validate the event before creating a song counter. A missing event or a null, empty or whitespace-only field raises `IllegalArgumentException`. Valid titles and IDs are case-sensitive.

Within a song, the first delivery binds a play ID to a listener. If another message pairs `Waves` and `e7` with `maya` after Alex's play, PulseStream rejects the conflict with `IllegalArgumentException`. The original play remains associated with Alex and both counts stay intact. A caller can catch the exception and continue with the next event.

## How it works

[PulseStream](PulseStream.java) uses a `HashMap` to look up a counter by song title. The first play creates a counter. Later events for that title reuse it, even when plays for other songs arrive in between.

[SongCounter](SongCounter.java) maps each play ID to its original listener with `putIfAbsent`. The map size gives the play count. A `HashSet` holds distinct listener IDs, so a repeat play from an existing listener increases only the play count.

## Design trade-offs

- **Identity.** Play IDs are scoped to a song title. Two tracks with the same title share a counter. A stable track ID would distinguish them.
- **Memory.** Exact counts require keeping every distinct play ID and listener ID for each song. Memory use grows with the number of distinct IDs.
- **Recovery.** One Java process handles the sample events in memory. Restarting the demo rebuilds the counts from the sample input. A live service would need a way to recover its state after a restart.
