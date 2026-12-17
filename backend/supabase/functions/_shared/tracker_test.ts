import { assertEquals } from "jsr:@std/assert@1";
import { detect, type Source, trackedAsset, workerVerdict } from "./tracker.ts";
import ghLatest from "./testdata/tracker/github-v2rayng-latest.json" with { type: "json" };
import fdroidPkg from "./testdata/tracker/fdroid-org.fdroid.fdroid.json" with { type: "json" };
import headTivimate from "./testdata/tracker/head-tivimate.json" with { type: "json" };

type Call = { url: string; init?: RequestInit };
function fake(answer: (url: string, init?: RequestInit) => Response | Promise<Response>) {
  const calls: Call[] = [];
  const f = ((input: string | URL | Request, init?: RequestInit) => {
    const url = String(input);
    calls.push({ url, init });
    return Promise.resolve().then(() => answer(url, init));
  }) as typeof fetch;
  return { f, calls };
}
const jsonRes = (status: number, body: unknown, headers: Record<string, string> = {}) =>
  new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json", ...headers } });
const hdr = (c: Call, k: string) => (c.init?.headers as Record<string, string> | undefined)?.[k];

const src = (s: Partial<Source>): Source => ({
  source_id: "00000000-0000-0000-0000-000000000001", kind: "github_release", locator: "2dust/v2rayNG",
  asset_name: null, last_seen: null, etag: null, ...s,
});

// ---- GitHub releases ----

Deno.test("github: the listed release is still the latest (recorded v2rayNG answer)", async () => {
  const { f, calls } = fake(() => jsonRes(200, ghLatest, { etag: 'W/"e142"' }));
  const d = await detect(src({ asset_name: "v2rayNG_2.3.15_arm64-v8a.apk", last_seen: "2.3.15" }), { fetch: f });
  assertEquals(calls[0].url, "https://api.github.com/repos/2dust/v2rayNG/releases/latest");
  assertEquals(d.seen, "2.3.15");
  assertEquals(d.etag, 'W/"e142"');
  assertEquals(d.hold, null);
  assertEquals(d.error, null);
  assertEquals(d.detail.asset, "v2rayNG_2.3.15_arm64-v8a.apk");
  assertEquals(d.detail.apk_url, "https://github.com/2dust/v2rayNG/releases/download/2.3.15/v2rayNG_2.3.15_arm64-v8a.apk");
});

Deno.test("github: a new release continues the same build (version swapped in the file name)", async () => {
  const { f } = fake(() => jsonRes(200, ghLatest));
  const d = await detect(src({ asset_name: "v2rayNG_2.3.14_arm64-v8a.apk", last_seen: "2.3.14" }), { fetch: f });
  assertEquals(d.seen, "2.3.15");
  assertEquals(d.hold, null);
  assertEquals(d.detail.asset, "v2rayNG_2.3.15_arm64-v8a.apk", "not the -fdroid build or another CPU type");
});

Deno.test("github: an ETag is sent back, a token when there is one, and 304 means unchanged", async () => {
  const { f, calls } = fake(() => new Response(null, { status: 304 }));
  const d = await detect(src({ etag: 'W/"abc"' }), { fetch: f, githubToken: "t0k" });
  assertEquals(hdr(calls[0], "if-none-match"), 'W/"abc"');
  assertEquals(hdr(calls[0], "authorization"), "Bearer t0k");
  assertEquals(d, { seen: null, etag: null, notModified: true, hold: null, detail: {}, error: null });
});

Deno.test("github: no release, rate limits and bad answers are errors to record", async () => {
  for (const [status, code] of [[404, "github_no_release"], [403, "github_http_403"], [429, "github_http_429"], [500, "github_http_500"]] as const) {
    assertEquals((await detect(src({}), { fetch: fake(() => jsonRes(status, {})).f })).error, code);
  }
  assertEquals((await detect(src({}), { fetch: fake(() => jsonRes(200, { assets: [] })).f })).error, "github_bad_answer");
  assertEquals((await detect(src({}), { fetch: fake(() => new Response("<html>", { status: 200 })).f })).error, "github_bad_answer");
});

Deno.test("github: a renamed or ambiguous file is held for review", () => {
  const a = (name: string) => ({ name, browser_download_url: `https://github.com/o/r/releases/download/v2/${name}`, size: 1 });
  assertEquals(trackedAsset([a("app-universal.apk")], "v2", "app-v1.apk", "v1").hold, "asset_renamed");
  assertEquals(trackedAsset([a("app-arm64-v8a.apk"), a("app-armeabi-v7a.apk")], "v2", "app.apk", "v1"), { asset: null, hold: "asset_ambiguous" });
  assertEquals(trackedAsset([a("app.apk")], "v2", null, null), { asset: a("app.apk"), hold: null });
  assertEquals(trackedAsset([a("app.apk")], "v2", "app.apk", "v1").hold, null, "same name: same build");
  assertEquals(trackedAsset([a("my app 2.apk")], "v2", "my%20app%201.apk", "v1").asset?.name, "my app 2.apk", "URL-encoded names");
  // SmartTube's tags carry a suffix the file names don't (seen in the local dry run).
  const st = ["arm64-v8a", "armeabi-v7a", "universal", "x86"].map((abi) => a(`SmartTube_stable_32.97_${abi}.apk`));
  assertEquals(trackedAsset(st, "32.97s", "SmartTube_stable_32.80_universal.apk", "32.80s"),
    { asset: a("SmartTube_stable_32.97_universal.apk"), hold: null });
  assertEquals(trackedAsset([a("app-1.2.4.apk")], "v1.2.4", "app-1.2.3.apk", "v1.2.3").hold, null, "a v prefix");
  // Build numbers in the name (NOVA, ProtonVPN, both seen in the real releases).
  const nova = ["arm64-v8a", "universal", "x86"].map((abi) => a(`org.courville.nova-2677959-6.6.15-20261216.1554-${abi}-release.apk`));
  assertEquals(trackedAsset(nova, "v6.6.15", "org.courville.nova-2677366-6.6.12-20261209.1911-universal-release.apk", "v6.6.12").asset?.name,
    "org.courville.nova-2677959-6.6.15-20261216.1554-universal-release.apk");
  const proton = [a("ProtonVPN-5.22.38.0.605223800.-production-vanilla-direct-release.apk"),
    a("ProtonVPN-5.22.38.0.605223800.-production-vanilla-openSource-release-fdroid.apk")];
  assertEquals(trackedAsset(proton, "5.22.38.0", "ProtonVPN-5.22.3.0.605220300.-production-vanilla-direct-release.apk", "5.22.3.0"),
    { asset: proton[0], hold: null });
  // Two files of the same shape: not guessed.
  assertEquals(trackedAsset([a("app-1-arm.apk"), a("app-2-arm.apk"), a("app-3-x86.apk")], "v9", "app-0-arm.apk", "v8"),
    { asset: null, hold: "asset_ambiguous" });
});

Deno.test("github: a bad locator is refused before any request", async () => {
  const { f, calls } = fake(() => jsonRes(200, ghLatest));
  for (const locator of ["../../user", "a/b/c", "a b/c", ""]) {
    assertEquals((await detect(src({ locator }), { fetch: f })).error, "bad_locator");
  }
  assertEquals(calls.length, 0);
});

// ---- F-Droid ----

Deno.test("fdroid: the suggested version code and its versioned file (recorded F-Droid answer)", async () => {
  const { f, calls } = fake(() => jsonRes(200, fdroidPkg));
  const d = await detect(src({ kind: "fdroid", locator: "org.fdroid.fdroid", last_seen: "2000052" }), { fetch: f });
  assertEquals(calls[0].url, "https://f-droid.org/api/v1/packages/org.fdroid.fdroid");
  assertEquals(d.seen, "2000053");
  assertEquals(d.hold, null);
  assertEquals(d.detail, { version_code: 2000053, version_name: "2.0.3", apk_url: "https://f-droid.org/repo/org.fdroid.fdroid_2000053.apk" });
});

Deno.test("fdroid: a lower suggested version is held; missing packages and bad answers are errors", async () => {
  const lower = await detect(src({ kind: "fdroid", locator: "org.fdroid.fdroid", last_seen: "2000060" }), { fetch: fake(() => jsonRes(200, fdroidPkg)).f });
  assertEquals(lower.hold, "lower_version");
  const s = src({ kind: "fdroid", locator: "org.example.app" });
  assertEquals((await detect(s, { fetch: fake(() => jsonRes(404, {})).f })).error, "fdroid_not_found");
  assertEquals((await detect(s, { fetch: fake(() => jsonRes(200, { suggestedVersionCode: "12" })).f })).error, "fdroid_bad_answer");
  assertEquals((await detect(src({ kind: "fdroid", locator: "not a package" }), { fetch: fake(() => jsonRes(200, fdroidPkg)).f })).error, "bad_locator");
});

// ---- Latest-only links ----

Deno.test("url_rolling: HEAD only, and the validators become what was seen (recorded TiviMate answer)", async () => {
  const { f, calls } = fake(() => new Response(null, { status: headTivimate.status, headers: headTivimate.headers }));
  const d = await detect(src({ kind: "url_rolling", locator: headTivimate.url }), { fetch: f });
  assertEquals(calls[0].init?.method, "HEAD");
  assertEquals(d.seen, '"024585f9ff0d08cb6b9a7471d8c8ba63" | Mon, 22 Jun 2026 15:12:36 GMT | 21122308');
  assertEquals(d.detail.content_length, 21122308);
  assertEquals(d.detail.content_type, "application/vnd.android.package-archive");
});

Deno.test("url_rolling: no validators means nothing to compare (seen = null); errors and bad links are recorded", async () => {
  const s = src({ kind: "url_rolling", locator: "https://example.org/app.apk" });
  const none = await detect(s, { fetch: fake(() => new Response(null, { status: 200 })).f });
  assertEquals([none.seen, none.error], [null, null]);
  assertEquals((await detect(s, { fetch: fake(() => new Response(null, { status: 404 })).f })).error, "http_404");
  const { f, calls } = fake(() => new Response(null, { status: 200 }));
  for (const locator of ["http://example.org/a.apk", "https://user:pw@example.org/a.apk", "not a url"]) {
    assertEquals((await detect(src({ kind: "url_rolling", locator }), { fetch: f })).error, "bad_locator");
  }
  assertEquals(calls.length, 0);
});

// ---- Failures never throw ----

Deno.test("network failures and timeouts are recorded, never thrown", async () => {
  const down = await detect(src({}), { fetch: fake(() => { throw new TypeError("dns failure"); }).f });
  assertEquals(down.error, "unreachable");
  const slow = fake((_u, init) => new Promise<Response>((_, reject) => {
    init?.signal?.addEventListener("abort", () => reject(init.signal!.reason));
  }));
  assertEquals((await detect(src({}), { fetch: slow.f, timeoutMs: 20 })).error, "timeout");
  assertEquals((await detect(src({ kind: "something" as never }), { fetch: slow.f })).error, "unknown_kind");
});

// ---- Inspect stage: the worker's answers ----

Deno.test("inspect: the worker's facts are kept, its images are not", () => {
  const body = {
    package_name: "com.v2ray.ang", version_code: 715, version_name: "2.3.16", min_sdk: 21, target_sdk: 35,
    cert_sha256: "c".repeat(64), file_sha256: "f".repeat(64), file_size: 1234, label: "v2rayNG", permissions: ["a"],
    leanback: true, icon: { mime: "image/png", base64: "AAAA" }, banner: null,
  };
  const v = workerVerdict(200, body);
  assertEquals(v.error, null);
  assertEquals(v.facts, {
    package_name: "com.v2ray.ang", version_code: 715, version_name: "2.3.16", min_sdk: 21,
    cert_sha256: "c".repeat(64), file_sha256: "f".repeat(64), file_size: 1234, label: "v2rayNG", permissions: ["a"],
  });
});

Deno.test("inspect: refusals about the file are final; everything else is retried", () => {
  for (const code of ["not_an_apk", "signature_invalid", "multiple_signers", "too_large", "url_blocked"]) {
    assertEquals(workerVerdict(422, { error: code, message: "x" }), { facts: null, error: `worker:${code}`, final: true });
  }
  for (const [status, body, error] of [
    [422, { error: "download_failed" }, "worker:download_failed"],
    [422, { error: "timeout" }, "worker:timeout"],
    [503, { error: "busy" }, "worker:busy"],
    [401, { error: "unauthorized" }, "worker:unauthorized"],
    [500, null, "worker:http_500"],
    [0, null, "worker:unreachable"],
    [200, { nope: true }, "worker:http_200"],
    [422, { error: "Weird Code; drop table" }, "worker:http_422"],
  ] as const) {
    assertEquals(workerVerdict(status, body), { facts: null, error, final: false }, String(error));
  }
});
