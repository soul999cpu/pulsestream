# PulseStream

[![Verify PulseStream](https://github.com/soul999cpu/pulsestream/actions/workflows/verify.yml/badge.svg)](https://github.com/soul999cpu/pulsestream/actions/workflows/verify.yml)

PulseStream counts song plays and unique listeners, even when a client sends the same play more than once. It uses **Java 17, Spring Boot, Kafka, PostgreSQL and Redis**. The browser demo lets you send a play, retry the original message and compare the counts.

In a [local benchmark](docs/benchmark.md), 1,100 deliveries produced exactly **1,000 plays and 100 listeners**. The test measures both the time to accept the messages and the time to see the correct totals.

![PulseStream showing two plays and two listeners after four deliveries, including two retries](docs/play-lab.jpg)

## Try it locally

Choose one mode at a time. Both serve the same page at [http://localhost:8080](http://localhost:8080).

### Full stack with Docker Compose

From the repository root, run the following command with Docker Desktop or Docker Engine and Compose v2 or later.

```sh
docker compose up --build -d --wait
```

Open the page and look for **Kafka stack**. Select **Alex**, click **Send play**, then **Retry last**. Select **Maya** and click **Send play**. In a fresh database you should see two plays and two listeners after three queued messages. Each retry reuses both the original ID and listener, even if you change the selection.

`docker compose logs -f app` shows the service logs. Use `docker compose down` to stop the stack. Named volumes preserve the database, Kafka records and consumer offsets across restarts.

### In-memory demo with Java

Use a JDK 17 or newer. The Maven Wrapper downloads Maven and dependencies on its first run. On Linux or macOS, install `unzip` so the wrapper can verify the pinned ZIP.

**Windows PowerShell**

```powershell
.\mvnw.cmd clean verify
java -jar target/pulsestream.jar --serve
```

**macOS and Linux**

```sh
./mvnw clean verify
java -jar target/pulsestream.jar --serve
```

**Session demo** shows **Counted** or **Duplicate** immediately. Each browser session has its own in-memory counters, a limit of 500 submissions and a 15-minute idle timeout. Restarting the app clears them. The demo sends sample events without playing audio.

Run `java -jar target/pulsestream.jar` without `--serve` for the [original command-line walkthrough](docs/counter.md). That example covers Java records, maps, sets and the difference between a retry and a repeat listen.

## How a play becomes a count

```mermaid
flowchart TD
    A["POST /api/plays"] --> B{"Valid fields?"}
    B -- No --> C["400 Bad Request"]
    B -- Yes --> D["Kafka plays topic"]
    D --> E["202 with partition and offset"]
    D --> F["Consumer"]
    F --> G{"Play ID for this song"}
    G -- New --> H["Commit play, listener and totals in PostgreSQL"]
    G -- Retry --> I["Keep counts unchanged"]
    G -- Conflict --> J["Kafka rejection topic"]
    H --> K["Evict cached totals"]
    I --> K
    L["GET /api/stats"] --> M{"Redis hit?"}
    M -- Yes --> N["Return counts"]
    M -- No --> O["Read PostgreSQL and fill cache"]
    O --> N
```

- **Ordering.** [StackPlays](src/main/java/io/github/soul999cpu/pulsestream/StackPlays.java) keys messages by song name. Messages for the same title use the same partition. A 202 receipt confirms Kafka accepted a message. Counting happens asynchronously.
- **Idempotency.** [PlayLedger](src/main/java/io/github/soul999cpu/pulsestream/PlayLedger.java) writes the play, listener membership and counters in one transaction. The [primary keys](src/main/resources/schema.sql) enforce one play per `(song_name, play_id)` and one listener per `(song_name, listener_id)`. A replay after a database commit leaves the counts unchanged.
- **Recovery.** The consumer commits offsets in batches. Database failures trigger retries. A malformed Kafka record or conflicting listener goes to `pulsestream.rejected.v1`. The consumer waits for the rejection acknowledgement before moving past it. Rejections carry the source topic, partition and offset so duplicate reports can be identified.
- **Cache consistency.** [StatsCache](src/main/java/io/github/soul999cpu/pulsestream/StatsCache.java) reads through to PostgreSQL on a cache miss or Redis error. A committed play evicts cached totals. A concurrent read or missed eviction can leave an older snapshot until its two-second TTL expires. Consumer lag can delay fresh counts further.

## HTTP API

All three event fields must be nonblank, case-sensitive strings of at most 160 UTF-16 code units without NUL. A new listen needs a new `playId`. Keep the same ID if a request times out.

| Request | Session demo | Kafka stack |
| --- | --- | --- |
| `POST /api/plays` | 200 with `counted` or `duplicate` | 202 with `queued`, partition and offset |
| Same song and play ID with a different listener | 409 conflict | 202, then a rejection on Kafka |
| `GET /api/stats?songName=Waves` | Counts for the current session | Shared, eventually consistent counts |
| `GET /api/health` | App is up, mode `demo` | App is up, mode `stack` |

Malformed requests return 400. Unknown songs return 404. A demo session over its limit returns 429. An unavailable broker or data store can return 503. The health endpoint checks application liveness. The integration test checks the whole pipeline.

**PowerShell example** — run these commands in a second terminal. The web session keeps the same cookie across requests.

```powershell
$api = "http://localhost:8080/api"
$play = @{ songName = "Waves"; playId = "e7"; listenerId = "alex" } | ConvertTo-Json
Invoke-RestMethod "$api/plays" -Method Post -Body $play -ContentType "application/json" -SessionVariable session
Invoke-RestMethod "$api/plays" -Method Post -Body $play -ContentType "application/json" -WebSession $session
Invoke-RestMethod "$api/stats?songName=Waves" -WebSession $session
```

A fresh session returns one play and one listener. In stack mode, repeat the GET if the consumer is still catching up.

## Verification

[GitHub Actions](.github/workflows/verify.yml) runs the Java tests, builds the Docker image, starts all four services and checks the HTTP results and Kafka rejection topic. Successful pushes to `main` publish a downloadable JAR under the workflow run's artifacts.

| Check | Command from the repository root |
| --- | --- |
| Unit and Spring MVC tests | `./mvnw test` or `.\mvnw.cmd test` |
| End-to-end check against a running stack | `python3 scripts/verify.py` |
| Burst test with 100 extra deliveries | `python3 scripts/verify.py --events 1000 --workers 8` |
| Inspect a rejection after the end-to-end check | `docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic pulsestream.rejected.v1 --from-beginning --max-messages 1` |

Use `py` for Python on Windows. The [benchmark notes](docs/benchmark.md) include the workload, measurements and the trade-off between per-record and batch commits.

## Scope and limitations

This is a single-broker development deployment. Compose exposes only the app on loopback. It uses local database credentials and has no user authentication. A public multi-user service would need access controls, managed secrets, rate limits and replicated infrastructure. Titles currently identify songs, so different recordings with identical titles share a counter. Exact retry detection retains every play ID, which makes storage grow over time.
