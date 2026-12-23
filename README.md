# PulseStream

PulseStream is a Java prototype that counts plays and unique listeners for each song as play events arrive. If a music app retries a message, the same play can arrive twice. PulseStream counts it once. When the listener plays the song again, a new play ID increases the play count.

## Run the demo

Use a JDK with `javac` and `java` on your path. The demo was tested with OpenJDK 21 and uses only the Java standard library.

Run both commands from the repository root.

```sh
javac SongCounter.java PulseStream.java
java PulseStream
```

You can also open [PulseStream.java](PulseStream.java) in VS Code and select **Run** above `main`.

The demo processes seven events. The output lists the following totals in any order.

| Song | Plays | Unique listeners |
| --- | ---: | ---: |
| Midnight | 4 | 2 |
| Sunrise | 1 | 1 |
| Waves | 2 | 1 |

## Reproduce a retry

Alex plays *Waves* twice in the demo, with IDs `e6` and `e7`. Try each row below as a separate experiment. Insert one call immediately before `stream.printAllStats();` in `PulseStream.main`, then recompile and run.

| Added event | What happened | Waves plays | Waves listeners |
| --- | --- | ---: | ---: |
| `stream.processPlay("Waves", "e7", "alex");` | The app retries Alex's second play | 2 | 1 |
| `stream.processPlay("Waves", "e8", "alex");` | Alex plays the song again | 3 | 1 |
| `stream.processPlay("Waves", "e8", "maya");` | Maya plays the song for the first time | 3 | 2 |

In the first case, eight messages describe seven distinct plays. In the other two cases, the new play ID brings the total to eight. Remove the extra call to restore the original demo.

## How it works

[PulseStream](PulseStream.java) uses a `HashMap` to look up a counter by song title. The first play creates a counter. Later events for that title reuse it, even when plays for other songs arrive in between.

[SongCounter](SongCounter.java) keeps two `HashSet` collections per song. The number of distinct play IDs gives the play count. The number of distinct listener IDs gives the audience size. Each incoming event updates both sets, so reporting totals requires no scan of earlier events.

## Design trade-offs

- **Identity.** The demo assumes each retry preserves the song, play ID and listener ID. Two tracks with the same title share a counter. A stable track ID would distinguish them.
- **Memory.** Exact counts require keeping every distinct play ID and listener ID for each song. Memory use grows with the number of distinct IDs.
- **Recovery.** One Java process handles the sample events in memory. Restarting the demo rebuilds the counts from the sample input. A live service would need a way to recover its state after a restart.
