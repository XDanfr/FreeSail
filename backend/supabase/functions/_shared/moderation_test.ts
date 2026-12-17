import { assertEquals } from "jsr:@std/assert@1";
import { readVirusTotal } from "./moderation.ts";

const stats = (s: Record<string, number>) => ({ data: { attributes: { last_analysis_stats: s } } });
const verdict = (s: Record<string, number>) => readVirusTotal(200, stats(s)).verdict;

Deno.test("a finished scan with no hits is clean", () => {
  assertEquals(verdict({ malicious: 0, suspicious: 0, harmless: 0, undetected: 66 }), "clean");
});

Deno.test("an unfinished scan is pending, never clean", () => {
  assertEquals(verdict({ malicious: 0, suspicious: 0, harmless: 0, undetected: 0 }), "pending");
  assertEquals(verdict({ malicious: 0, undetected: 5 }), "pending");
  assertEquals(readVirusTotal(200, {}).verdict, "pending");
});

Deno.test("one or two hits leave it to a person; three reject", () => {
  assertEquals(readVirusTotal(200, stats({ malicious: 1, suspicious: 1, undetected: 60 })), { verdict: "unknown", hits: 2, missing: false });
  assertEquals(verdict({ malicious: 3, undetected: 60 }), "flagged");
});

Deno.test("never seen asks for an upload; errors and rate limits don't", () => {
  assertEquals(readVirusTotal(404, null), { verdict: "pending", hits: 0, missing: true });
  for (const s of [401, 429, 500]) assertEquals(readVirusTotal(s, null), { verdict: "pending", hits: 0, missing: false });
});

// ---- VirusTotal through the worker (the key lives only there) ----
import { workerVirusTotalScanner } from "./moderation.ts";

const SHA = "a".repeat(64);
function fakeWorker(answer: () => Response | Promise<Response>) {
  const calls: { url: string; init?: RequestInit }[] = [];
  const f = ((input: string | URL | Request, init?: RequestInit) => {
    calls.push({ url: String(input), init });
    return Promise.resolve(answer());
  }) as typeof fetch;
  return { f, calls };
}
const workerJson = (status: number, body: unknown) => new Response(JSON.stringify(body), { status });

Deno.test("lookups go to the worker with the worker secret and only the hash", async () => {
  const { f, calls } = fakeWorker(() => workerJson(200, { status: 200, stats: { malicious: 0, suspicious: 0, harmless: 0, undetected: 66 } }));
  const r = await workerVirusTotalScanner("https://worker.example", "w".repeat(40), f).lookup(SHA);
  assertEquals(r, { verdict: "clean", hits: 0, missing: false });
  assertEquals(calls.length, 1);
  assertEquals(calls[0].url, "https://worker.example/vt/lookup");
  assertEquals(JSON.parse(String(calls[0].init?.body)), { sha256: SHA });
  assertEquals((calls[0].init?.headers as Record<string, string>).authorization, `Bearer ${"w".repeat(40)}`);
  assertEquals((calls[0].init?.headers as Record<string, string>)["x-apikey"], undefined);
});

Deno.test("the worker's answers keep the same verdicts as before", async () => {
  const scan = (body: unknown, status = 200) => workerVirusTotalScanner("https://w", "s", fakeWorker(() => workerJson(status, body)).f).lookup(SHA);
  assertEquals(await scan({ status: 200, stats: { malicious: 1, suspicious: 1, undetected: 60 } }), { verdict: "unknown", hits: 2, missing: false });
  assertEquals((await scan({ status: 200, stats: { malicious: 3, undetected: 60 } })).verdict, "flagged");
  assertEquals(await scan({ status: 404 }), { verdict: "pending", hits: 0, missing: true });
  for (const s of [401, 403, 429, 500]) assertEquals(await scan({ status: s }), { verdict: "pending", hits: 0, missing: false });
});

Deno.test("a worker without a key, a busy or broken worker, or no worker at all: pending, never clean", async () => {
  const scan = (answer: () => Response | Promise<Response>) => workerVirusTotalScanner("https://w", "s", fakeWorker(answer).f).lookup(SHA);
  const pending = { verdict: "pending", hits: 0, missing: false };
  assertEquals(await scan(() => workerJson(503, { error: "virustotal_not_configured" })), pending);
  assertEquals(await scan(() => workerJson(429, { error: "virustotal_quota" })), pending);
  assertEquals(await scan(() => workerJson(502, { error: "virustotal_unreachable" })), pending);
  assertEquals(await scan(() => workerJson(401, { error: "unauthorized" })), pending);
  assertEquals(await scan(() => new Response("not json", { status: 200 })), pending);
  assertEquals(await scan(() => workerJson(200, { stats: {} })), pending);
  assertEquals(await scan(() => Promise.reject(new Error("down"))), pending);
});
