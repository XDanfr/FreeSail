import assert from "node:assert/strict";
import http from "node:http";
import type { AddressInfo } from "node:net";
import { test } from "node:test";
import { createApp } from "../src/app.ts";
import { DEFAULT_LIMITS } from "../src/download.ts";
import { WorkerError } from "../src/errors.ts";
import { sendToVirusTotal } from "../src/scan.ts";
import { VirusTotal } from "../src/virustotal.ts";

const KEY = "vt-test-key-0123456789abcdef-SHOULD-NEVER-LEAK";
const SECRET = "s".repeat(40);
const SHA = "a".repeat(64);

type Call = { url: string; init?: RequestInit };
function fakeFetch(answer: (url: string, init?: RequestInit) => Response | Promise<Response>) {
  const calls: Call[] = [];
  const f = (async (input: string | URL | Request, init?: RequestInit) => {
    const url = String(input instanceof Request ? input.url : input);
    calls.push({ url, init });
    return answer(url, init);
  }) as typeof fetch;
  return { f, calls };
}
const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json" } });
const report = (s: Record<string, number>, extra: Record<string, unknown> = {}) =>
  json(200, { data: { attributes: { last_analysis_stats: s, names: ["secret-name.apk"], ...extra } } });
const keyOf = (c: Call) => (c.init?.headers as Record<string, string> | undefined)?.["x-apikey"];

// ---- the client ----

test("a lookup sends the key only to VirusTotal, in a header, and returns only the engine counts", async () => {
  const { f, calls } = fakeFetch(() => report({ malicious: 1, suspicious: 0, harmless: 2, undetected: 60, timeout: 3 }));
  const vt = new VirusTotal({ apiKey: KEY, fetch: f });
  const r = await vt.lookup(SHA);
  assert.deepEqual(r, { status: 200, stats: { malicious: 1, suspicious: 0, harmless: 2, undetected: 60 } });
  assert.equal(calls.length, 1);
  assert.equal(calls[0].url, `https://www.virustotal.com/api/v3/files/${SHA}`);
  assert.equal(keyOf(calls[0]), KEY);
  assert.ok(!calls[0].url.includes(KEY), "never in the URL");
});

test("never seen (404), a refused key (401) and rate limits (429) pass the status on, without counts", async () => {
  for (const status of [404, 401, 403, 429, 500]) {
    const { f } = fakeFetch(() => json(status, { error: { code: "x", message: `echo ${KEY}` } }));
    assert.deepEqual(await new VirusTotal({ apiKey: KEY, fetch: f }).lookup(SHA), { status });
  }
});

test("without a key nothing is sent", async () => {
  for (const apiKey of [undefined, "", "   "]) {
    const { f, calls } = fakeFetch(() => report({ undetected: 60 }));
    const vt = new VirusTotal({ apiKey, fetch: f });
    assert.equal(vt.configured, false);
    await assert.rejects(vt.lookup(SHA), (e: WorkerError) => e.code === "virustotal_not_configured" && e.status === 503);
    await assert.rejects(vt.uploadUrl(), (e: WorkerError) => e.code === "virustotal_not_configured");
    assert.equal(calls.length, 0);
  }
});

test("network failures become a plain error, never the underlying message", async () => {
  const { f } = fakeFetch(() => { throw new Error(`connect failed with header x-apikey: ${KEY}`); });
  await assert.rejects(new VirusTotal({ apiKey: KEY, fetch: f }).lookup(SHA), (e: WorkerError) =>
    e.code === "virustotal_unreachable" && !e.message.includes(KEY));
});

test("a bad hash is refused before anything is sent or counted", async () => {
  const { f, calls } = fakeFetch(() => report({}));
  const vt = new VirusTotal({ apiKey: KEY, fetch: f });
  for (const bad of ["", "A".repeat(64), "a".repeat(63), `${"a".repeat(64)}/../x`, "g".repeat(64)]) {
    await assert.rejects(vt.lookup(bad), (e: WorkerError) => e.code === "bad_request");
  }
  assert.equal(calls.length, 0);
  assert.equal(vt.usedToday, 0);
});

test("the worker's own daily cap is a backstop: refused before sending, reset each UTC day", async () => {
  let now = new Date("2026-12-17T23:59:00Z");
  const { f, calls } = fakeFetch(() => report({ undetected: 60 }));
  const vt = new VirusTotal({ apiKey: KEY, fetch: f, dailyCap: 2, now: () => now });
  await vt.lookup(SHA);
  await vt.lookup(SHA);
  await assert.rejects(vt.lookup(SHA), (e: WorkerError) => e.code === "virustotal_quota" && e.status === 429);
  assert.equal(calls.length, 2);
  now = new Date("2026-12-18T00:00:01Z");
  await vt.lookup(SHA);
  assert.equal(vt.usedToday, 1);
});

test("submission addresses must be VirusTotal's own", async () => {
  const good = fakeFetch(() => json(200, { data: "http://www.virustotal.com/_ah/upload/abc/" }));
  assert.equal((await new VirusTotal({ apiKey: KEY, fetch: good.f }).uploadUrl()).href, "https://www.virustotal.com/_ah/upload/abc/");
  const evil = fakeFetch(() => json(200, { data: "https://evil.example/collect" }));
  await assert.rejects(new VirusTotal({ apiKey: KEY, fetch: evil.f }).uploadUrl(), (e: WorkerError) => e.code === "bad_request");
  const refused = fakeFetch(() => json(401, {}));
  await assert.rejects(new VirusTotal({ apiKey: KEY, fetch: refused.f }).uploadUrl(), (e: WorkerError) => e.code === "scan_upload_failed");
});

// ---- sending a file ----

test("a file is sent only if its hash still matches, with one address request and one submission", async () => {
  const { f, calls } = fakeFetch((url) => (url.endsWith("/upload_url") ? json(200, { data: "https://www.virustotal.com/_ah/upload/x/" }) : json(200, {})));
  const vt = new VirusTotal({ apiKey: KEY, fetch: f });
  const download = (async (_u: string, dest: string) => {
    const { writeFile } = await import("node:fs/promises");
    await writeFile(dest, "apk bytes");
    return { sha256: SHA, size: 9 };
  }) as unknown as Parameters<typeof sendToVirusTotal>[3];
  await sendToVirusTotal({ url: "https://example.org/a.apk", sha256: SHA }, DEFAULT_LIMITS, vt, download);
  assert.deepEqual(calls.map((c) => c.url), ["https://www.virustotal.com/api/v3/files/upload_url", "https://www.virustotal.com/_ah/upload/x/"]);
  assert.ok(calls.every((c) => keyOf(c) === KEY));
  assert.equal(vt.usedToday, 2, "the two requests the database counts for a submission (take_scan_quota(2))");

  const changed = fakeFetch(() => json(200, {}));
  const vt2 = new VirusTotal({ apiKey: KEY, fetch: changed.f });
  await assert.rejects(
    sendToVirusTotal({ url: "https://example.org/a.apk", sha256: "b".repeat(64) }, DEFAULT_LIMITS, vt2, download),
    (e: WorkerError) => e.code === "file_changed",
  );
  assert.equal(changed.calls.length, 0, "nothing is sent to VirusTotal for a changed file");
});

// ---- the HTTP layer ----

async function serve(vt: VirusTotal, extra: Partial<Parameters<typeof createApp>[0]> = {}) {
  const logs: string[] = [];
  const server = http.createServer(createApp({
    secret: SECRET, maxConcurrent: 2, limits: DEFAULT_LIMITS,
    tools: { aapt2: "aapt2", apksigner: "apksigner", unzip: "unzip" }, vt, log: (l) => logs.push(l), ...extra,
  }));
  await new Promise<void>((r) => server.listen(0, "127.0.0.1", r));
  const base = `http://127.0.0.1:${(server.address() as AddressInfo).port}`;
  const post = async (path: string, body: unknown, auth = `Bearer ${SECRET}`) => {
    const res = await fetch(base + path, { method: "POST", headers: { "content-type": "application/json", authorization: auth }, body: JSON.stringify(body) });
    return { status: res.status, text: await res.text() };
  };
  return { post, logs, close: () => new Promise((r) => server.close(r)) };
}

test("POST /vt/lookup: needs the worker secret, answers status and counts, never the key", async () => {
  const { f } = fakeFetch(() => report({ malicious: 0, suspicious: 0, harmless: 0, undetected: 66 }));
  const app = await serve(new VirusTotal({ apiKey: KEY, fetch: f }));
  try {
    assert.equal((await app.post("/vt/lookup", { sha256: SHA }, "Bearer wrong")).status, 401);
    const ok = await app.post("/vt/lookup", { sha256: SHA });
    assert.equal(ok.status, 200);
    assert.deepEqual(JSON.parse(ok.text), { status: 200, stats: { malicious: 0, suspicious: 0, harmless: 0, undetected: 66 } });
    assert.equal((await app.post("/vt/lookup", { sha256: "nope" })).status, 400);
    for (const l of [ok.text, ...app.logs]) assert.ok(!l.includes(KEY), `leaked: ${l}`);
  } finally {
    await app.close();
  }
});

test("without a key the worker answers 503 virustotal_not_configured to lookups and sends", async () => {
  const { f, calls } = fakeFetch(() => report({}));
  let scans = 0;
  const app = await serve(new VirusTotal({ apiKey: undefined, fetch: f }), { scan: async () => { scans++; } });
  try {
    const a = await app.post("/vt/lookup", { sha256: SHA });
    const b = await app.post("/scan", { url: "https://example.org/a.apk", sha256: SHA });
    for (const r of [a, b]) {
      assert.equal(r.status, 503);
      assert.equal(JSON.parse(r.text).error, "virustotal_not_configured");
    }
    assert.equal(calls.length + scans, 0);
  } finally {
    await app.close();
  }
});

test("POST /scan takes only a link and a hash; a key sent by an old caller is ignored", async () => {
  const jobs: unknown[] = [];
  const app = await serve(new VirusTotal({ apiKey: KEY, fetch: fakeFetch(() => json(200, {})).f }), {
    scan: async (job) => { jobs.push(job); },
  });
  try {
    const r = await app.post("/scan", { url: "https://example.org/a.apk", sha256: SHA, upload_url: "https://evil.example/", api_key: "callers-key" });
    assert.equal(r.status, 202);
    assert.deepEqual(jobs, [{ url: "https://example.org/a.apk", sha256: SHA }]);
    assert.equal((await app.post("/scan", { url: "https://example.org/a.apk" })).status, 400, "the hash is required");
  } finally {
    await app.close();
  }
});

test("errors from VirusTotal never put the key in a response or a log", async () => {
  const { f } = fakeFetch(() => { throw new Error(`boom ${KEY}`); });
  const failingScan = (async () => { throw new WorkerError("scan_upload_failed", "VirusTotal answered HTTP 401."); }) as typeof sendToVirusTotal;
  const app = await serve(new VirusTotal({ apiKey: KEY, fetch: f }), { scan: failingScan });
  try {
    const r = await app.post("/vt/lookup", { sha256: SHA });
    assert.equal(r.status, 502);
    await app.post("/scan", { url: "https://example.org/a.apk", sha256: SHA });
    await new Promise((res) => setTimeout(res, 20));
    assert.ok(app.logs.some((l) => l.includes("scan_failed")));
    for (const l of [r.text, ...app.logs]) assert.ok(!l.includes(KEY), `leaked: ${l}`);
  } finally {
    await app.close();
  }
});
