const byId = id => document.getElementById(id);
const track = "Waves";
const hint = byId("hint");
let lastPlay;
let mode;
let busy = false;
let polling = false;
let readNumber = 0;

function drawWaves() {
  const lines = byId("lines");
  for (let layer = 0; layer < 38; layer++) {
    const wave = document.createElementNS("http://www.w3.org/2000/svg", "path");
    const y = 107 + layer * 3.8;
    const d = "M-5 " + y + " C120 " + (y - 8 + layer) + ",210 " + (y + 95 - layer * 2)
      + ",340 " + (y + 9) + " S465 " + (y - 25 + layer * 1.5) + ",490 " + (y - 20)
      + " V265 H-5Z";
    wave.setAttribute("d", d);
    wave.setAttribute("fill", "#1b302b");
    wave.setAttribute("stroke", "#ffbf81");
    wave.setAttribute("stroke-width", ".9");
    lines.append(wave);
  }
}

function controls(waiting) {
  busy = waiting;
  byId("send").disabled = waiting || !mode;
  byId("retry").disabled = waiting || !lastPlay;
  byId("refresh").disabled = waiting;
}

async function readStats() {
  const number = ++readNumber;
  const response = await fetch("/api/stats?songName=" + encodeURIComponent(track), { cache: "no-store" });
  if (!response.ok && response.status !== 404) throw new Error("Counts unavailable. Try Refresh.");
  const stats = response.ok ? await response.json() : {totalPlays: 0, uniqueListeners: 0};
  if (number !== readNumber) return;
  byId("plays").textContent = stats.totalPlays.toLocaleString();
  byId("listeners").textContent = stats.uniqueListeners.toLocaleString();
}

async function connect() {
  controls(true);
  try {
    const health = await fetch("/api/health", { cache: "no-store" });
    if (!health.ok) throw new Error("API offline. Try Refresh.");
    mode = (await health.json()).mode;
    const stack = mode === "stack";
    byId("mode").textContent = stack ? "Kafka stack" : "Session demo";
    byId("mode").classList.add("ready");
    byId("scope").textContent = stack
      ? "Shared counts from PostgreSQL. Kafka processes queued plays asynchronously."
      : "In-memory counts for this session. Resets after 15 minutes of inactivity.";
    await readStats();
    hint.textContent = "Each new play gets its own ID. A retry keeps the original ID and listener.";
  } catch (error) {
    byId("mode").textContent = "Unavailable";
    byId("mode").classList.remove("ready");
    hint.textContent = "Could not load the API. Try Refresh.";
  } finally {
    controls(false);
  }
}

function addDelivery(play, result) {
  byId("empty").hidden = true;
  const table = byId("events");
  const row = table.insertRow(0);
  const id = row.insertCell();
  id.textContent = play.playId.slice(0, 8);
  id.title = play.playId;
  row.insertCell().textContent = play.listenerId;
  const badge = document.createElement("span");
  badge.className = result.status;
  badge.textContent = result.status[0].toUpperCase() + result.status.slice(1);
  if (result.status === "queued") badge.title = "Partition " + result.partition + ", offset " + result.offset;
  row.insertCell().append(badge);
  if (table.rows.length > 4) table.deleteRow(-1);
}

async function submit(play) {
  if (!play || busy) return;
  controls(true);
  lastPlay = play;
  hint.textContent = "Sending play…";
  try {
    const response = await fetch("/api/plays", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(play)
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.error || "Delivery unconfirmed. Retry the last play.");
    addDelivery(play, result);
    if (result.status === "queued") {
      hint.textContent = "Kafka accepted this delivery at partition " + result.partition
        + ", offset " + result.offset + ". Counts update after processing.";
    } else if (result.status === "duplicate") {
      hint.textContent = "Same ID, same listener. Both counts stayed the same.";
    } else {
      hint.textContent = "Play counted. Retry it with the same ID or send another play.";
    }
    await readStats();
  } catch (error) {
    hint.textContent = error instanceof TypeError ? "Connection lost. Retry the last play." : error.message;
  } finally {
    controls(false);
  }
}

byId("send").addEventListener("click", () => {
  const id = Array.from(crypto.getRandomValues(new Uint8Array(16)),
    n => n.toString(16).padStart(2, "0")).join("");
  submit({ songName: track, playId: id, listenerId: document.querySelector("input:checked").value });
});
byId("retry").addEventListener("click", () => submit(lastPlay));
byId("refresh").addEventListener("click", connect);

drawWaves();
connect();
setInterval(async () => {
  if (mode !== "stack" || busy || polling || document.hidden) return;
  polling = true;
  try {
    await readStats();
  } catch (error) {
    if (!busy) hint.textContent = "Counts unavailable. Try Refresh.";
  } finally {
    polling = false;
  }
}, 1000);
