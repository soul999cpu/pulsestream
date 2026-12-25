# Measuring delivery and processing

A successful POST confirms Kafka accepted a message. A separate consumer updates PostgreSQL. Measuring only HTTP response time misses the work still waiting in Kafka.

## Reproduce the burst

Start the [Compose stack](../compose.yaml) and run the standard-library Python client from the repository root.

```sh
docker compose up --build -d --wait
python3 scripts/verify.py --events 1000 --workers 8
```

On Windows use `py` in place of `python3`. Each invocation runs a small correctness check, then uses a fresh song title. It submits 1,000 distinct play IDs for 100 listeners and resends every tenth ID with its original listener. All 1,100 messages share one partition because they use the same song key. This deliberately exercises one busy song.

[The client](../scripts/verify.py) requires a 202 receipt for every POST. It reports elapsed time until all acknowledgements arrive and checks the stats endpoint every 100 ms until it observes exactly 1,000 plays and 100 listeners. It fails if the counts do not converge within 60 seconds of the last acknowledgement.

## Local measurements

One Linux x86-64 development environment, with the client and all services on the same host. Java 17, Spring Boot 3.5.16, Kafka 4.0.2 with one broker, PostgreSQL 17.12, Redis 8.0.2 and Python 3.12.16 ran as individual processes. The Compose file uses Redis 7.4. These measurements exclude startup and the preliminary correctness check.

| Consumer offset policy | Accepted POSTs/s | Median HTTP | p95 HTTP | All POSTs acknowledged | Correct totals observed |
| --- | ---: | ---: | ---: | ---: | ---: |
| Per record, initial run | 809.6 | 9.0 ms | 18.6 ms | 1.36 s | 9.34 s |
| Batch, run 1 | 756.1 | 9.0 ms | 20.8 ms | 1.45 s | 2.51 s |
| Batch, run 2 | 1,208.1 | 5.9 ms | 11.7 ms | 0.91 s | 1.86 s |
| Batch, run 3 | 914.5 | 7.4 ms | 17.5 ms | 1.20 s | 2.15 s |
| Batch, fresh restart | 387.9 | 17.7 ms | 43.7 ms | 2.84 s | 3.81 s |

The last column starts at the first burst submission and includes polling. The POST rate describes broker acknowledgements. It cannot establish sustained throughput, individual event latency, or production capacity. Results varied between runs. There was only one per-record baseline, and the repeated runs shared a warm process.

## Why use batch commits

The initial run exposed a gap between HTTP completion and visible counts. With a per-record commit the consumer waited for a broker offset commit after every delivery. The current [consumer settings](../src/main/resources/application-stack.properties) let Spring Kafka commit offsets after a poll of up to 50 records. Each play still has its own PostgreSQL transaction.

A crash can replay the processed portion of a batch. A primary key on `(song_name, play_id)` makes that replay safe for the counters. A rejected record may be reported again, so rejection messages identify the original topic, partition and offset. To repeat the initial comparison, set `SPRING_KAFKA_LISTENER_ACK_MODE: record` in the app environment in Compose, recreate the app and run the same client.

For a longer capacity study, vary the number of distinct song keys, hold a steady arrival rate and measure consumer lag and database latency alongside requests per second.
