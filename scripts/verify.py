"""Check a running PulseStream stack, optionally timing a burst to one song."""

import argparse
from concurrent.futures import ThreadPoolExecutor
import json
from math import ceil
from statistics import median
from time import monotonic, sleep
from urllib.error import HTTPError
from urllib.parse import urlencode
from urllib.request import ProxyHandler, Request, build_opener
from uuid import uuid4


API = "http://127.0.0.1:8080/api/"
client = build_opener(ProxyHandler({}))


def request(path, expected=200, payload=None):
    data = json.dumps(payload).encode() if payload is not None else None
    query = Request(API + path, data, {"Content-Type": "application/json"})
    try:
        response = client.open(query, timeout=20)
    except HTTPError as error:
        if error.code != expected:
            raise
        response = error
    with response:
        body = response.read()
        if response.status != expected:
            raise RuntimeError(f"{path} returned {response.status}, expected {expected}: {body[:250]}")
        return json.loads(body) if body else None


def publish(song, play, listener):
    event = {"songName": song, "playId": play, "listenerId": listener}
    start = monotonic()
    ack = request("plays", 202, event)
    elapsed = monotonic() - start
    if ack["status"] != "queued" or ack["playId"] != play or ack["offset"] < 0:
        raise RuntimeError(f"Bad Kafka acknowledgement: {ack}")
    return ack, elapsed


def wait_for_counts(song, plays, listeners):
    path = "stats?" + urlencode({"songName": song})
    expected = {"totalPlays": plays, "uniqueListeners": listeners}
    deadline = monotonic() + 60
    current = None
    while monotonic() < deadline:
        try:
            current = request(path)
        except HTTPError as error:
            if error.code != 404:
                raise
            error.close()
        if current == expected:
            return
        sleep(0.1)
    raise RuntimeError(f"{song} expected {expected}, got {current}")


def smoke():
    if request("health") != {"status": "up", "mode": "stack"}:
        raise RuntimeError("Start the Kafka stack with docker compose up --build --wait")
    song = "Check " + uuid4().hex
    other = song + " B"
    request("stats?" + urlencode({"songName": song}), 404)
    request("plays", 400, {"songName": song, "playId": "", "listenerId": "alex"})
    first, _ = publish(song, "e1", "alex")
    wait_for_counts(song, 1, 1)
    retry, _ = publish(song, "e1", "alex")
    if first["partition"] != retry["partition"] or first["offset"] >= retry["offset"]:
        raise RuntimeError("Expected two ordered messages for the same song")
    publish(song, "e1", "wrong-listener")
    publish(other, "e1", "maya")
    publish(song, "e2", "alex")
    publish(song, "e3", "maya")
    wait_for_counts(song, 3, 2)
    wait_for_counts(other, 1, 1)
    print(f"PASS {song}: validation, retries, conflict, two songs and two listeners")


def benchmark(events, workers):
    song = "Burst " + uuid4().hex
    ids = list(range(events))
    ids.extend(range(0, events, 10))

    def send(i):
        return publish(song, str(i), str(i % 100))[1] * 1000

    start = monotonic()
    with ThreadPoolExecutor(max_workers=workers) as pool:
        latencies = sorted(pool.map(send, ids))
    queued = monotonic() - start
    wait_for_counts(song, events, min(events, 100))
    complete = monotonic() - start
    p95 = latencies[ceil(0.95 * len(ids)) - 1]
    print(f"PASS {song}: {len(ids)} POSTs, {events} plays, {min(events, 100)} listeners")
    print(f"{workers} workers, {len(ids)/queued:.1f} accepted POSTs/s over {queued:.2f}s")
    print(f"HTTP acknowledgement p50 {median(latencies):.1f} ms, p95 {p95:.1f} ms")
    print(f"Correct counts observed {complete:.2f}s after the burst started")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--events", type=int, default=0, help="distinct plays before extra retries")
    parser.add_argument("--workers", type=int, default=8)
    args = parser.parse_args()
    if args.events < 0 or args.workers < 1:
        parser.error("Use a nonnegative event count and at least one worker")
    smoke()
    if args.events:
        benchmark(args.events, args.workers)
