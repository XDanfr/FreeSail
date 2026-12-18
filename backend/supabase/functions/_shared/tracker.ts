// Source tracker, detect stage (roadmap PR 6, decision 0004). Looks at one
// source upstream and reports what it sees; the database
// (record_source_check) decides whether that is new and logs it. DRY RUN:
// nothing is downloaded, scanned or published here.
//
//   github_release  GET the latest release (conditional on the last ETag)
//   fdroid          GET F-Droid's package API (suggested version code)
//   url_rolling     HEAD the link (ETag, Last-Modified, Content-Length)

import { type Asset, chooseAsset } from "./github.ts";

export type SourceKind = "github_release" | "fdroid" | "url_rolling";

/** A row from claim_sources. */
export interface Source {
  source_id: string;
  kind: SourceKind;
  locator: string;
  asset_name: string | null;
  last_seen: string | null;
  etag: string | null;
}

/** What one check saw, in record_source_check's terms. */
export interface Detection {
  seen: string | null;
  etag: string | null;
  notModified: boolean;
  hold: string | null;
  detail: Record<string, unknown>;
  error: string | null;
}

export interface DetectOptions {
  fetch?: typeof fetch;
  githubToken?: string;
  timeoutMs?: number;
}

const REPO = /^[A-Za-z0-9_.-]+\/[A-Za-z0-9_.-]+$/;
const PACKAGE = /^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$/;

const result = (d: Partial<Detection>): Detection => ({
  seen: null, etag: null, notModified: false, hold: null, detail: {}, error: null, ...d,
});

function decoded(name: string): string {
  try {
    return decodeURIComponent(name);
  } catch {
    return name;
  }
}

// How a tag can appear in a file name: "v1.2.3" as "1.2.3", "32.80s" as "32.80".
function versionForms(tag: string): string[] {
  const bare = tag.replace(/^v(?=\d)/i, "");
  const numeric = tag.match(/\d+(?:\.\d+)+/)?.[0];
  return numeric && numeric !== bare ? [bare, numeric] : [bare];
}

/**
 * The asset of a new release that continues the one tracked so far: the same
 * file name, the same name with the old version swapped for the new one, or
 * the only file whose name differs from the old one in its numbers alone.
 * Otherwise the ingest's own choice, held for review because the file
 * changed name (it may be a different build); or nothing, held.
 */
export function trackedAsset(
  assets: Asset[], tag: string, previousName: string | null, previousTag: string | null,
): { asset: Asset | null; hold: string | null } {
  const apks = assets.filter((a) => a.name.toLowerCase().endsWith(".apk"));
  if (previousName) {
    const prev = decoded(previousName);
    const same = apks.find((a) => a.name === prev);
    if (same) return { asset: same, hold: null };
    if (previousTag) {
      const olds = versionForms(decoded(previousTag));
      const news = versionForms(tag);
      for (let i = 0; i < olds.length && i < news.length; i++) {
        if (!olds[i] || !prev.includes(olds[i])) continue;
        const want = prev.split(olds[i]).join(news[i]);
        const next = apks.find((a) => a.name === want);
        if (next) return { asset: next, hold: null };
      }
    }
    // Build numbers and dates in the name too: the same name with only the
    // numbers changed, if exactly one file has it.
    const shape = (n: string) => n.replace(/\d+/g, "#");
    const alike = apks.filter((a) => shape(a.name) === shape(prev));
    if (alike.length === 1) return { asset: alike[0], hold: null };
  }
  const auto = chooseAsset(assets, tag);
  if (!auto.ok) return { asset: null, hold: "asset_ambiguous" };
  return { asset: auto.asset, hold: previousName ? "asset_renamed" : null };
}

async function github(s: Source, f: typeof fetch, token: string | undefined, signal: AbortSignal): Promise<Detection> {
  if (!REPO.test(s.locator)) return result({ error: "bad_locator" });
  const headers: Record<string, string> = {
    accept: "application/vnd.github+json", "user-agent": "FreeSail-tracker", "x-github-api-version": "2022-11-28",
  };
  if (token) headers.authorization = `Bearer ${token}`;
  if (s.etag) headers["if-none-match"] = s.etag;
  const res = await f(`https://api.github.com/repos/${s.locator}/releases/latest`, { headers, signal });
  if (res.status === 304) {
    await res.body?.cancel();
    return result({ notModified: true });
  }
  if (!res.ok) {
    await res.body?.cancel();
    return result({ error: res.status === 404 ? "github_no_release" : `github_http_${res.status}` });
  }
  // deno-lint-ignore no-explicit-any
  const rel: any = await res.json().catch(() => null);
  if (typeof rel?.tag_name !== "string" || !rel.tag_name) return result({ error: "github_bad_answer" });
  const assets: Asset[] = Array.isArray(rel.assets)
    ? rel.assets.filter((a: Asset) => typeof a?.name === "string" && typeof a?.browser_download_url === "string")
    : [];
  const pick = trackedAsset(assets, rel.tag_name, s.asset_name, s.last_seen);
  return result({
    seen: rel.tag_name,
    etag: res.headers.get("etag"),
    hold: pick.hold,
    detail: {
      tag: rel.tag_name,
      asset: pick.asset?.name ?? null,
      apk_url: pick.asset?.browser_download_url ?? null,
      size: pick.asset?.size ?? null,
      published_at: typeof rel.published_at === "string" ? rel.published_at : null,
    },
  });
}

async function fdroid(s: Source, f: typeof fetch, signal: AbortSignal): Promise<Detection> {
  if (!PACKAGE.test(s.locator)) return result({ error: "bad_locator" });
  const res = await f(`https://f-droid.org/api/v1/packages/${s.locator}`, {
    headers: { accept: "application/json", "user-agent": "FreeSail-tracker" }, signal,
  });
  if (!res.ok) {
    await res.body?.cancel();
    return result({ error: res.status === 404 ? "fdroid_not_found" : `fdroid_http_${res.status}` });
  }
  // deno-lint-ignore no-explicit-any
  const body: any = await res.json().catch(() => null);
  const code = body?.suggestedVersionCode;
  if (!Number.isSafeInteger(code) || code <= 0) return result({ error: "fdroid_bad_answer" });
  // deno-lint-ignore no-explicit-any
  const name = Array.isArray(body.packages) ? body.packages.find((p: any) => p?.versionCode === code)?.versionName : null;
  const listed = s.last_seen && /^\d+$/.test(s.last_seen) ? Number(s.last_seen) : null;
  return result({
    seen: String(code),
    hold: listed !== null && code < listed ? "lower_version" : null,
    detail: {
      version_code: code,
      version_name: typeof name === "string" ? name : null,
      apk_url: `https://f-droid.org/repo/${s.locator}_${code}.apk`,
    },
  });
}

async function rolling(s: Source, f: typeof fetch, signal: AbortSignal): Promise<Detection> {
  let url: URL;
  try {
    url = new URL(s.locator);
  } catch {
    return result({ error: "bad_locator" });
  }
  if (url.protocol !== "https:" || url.username || url.password) return result({ error: "bad_locator" });
  const res = await f(url.href, { method: "HEAD", redirect: "follow", headers: { "user-agent": "FreeSail-tracker" }, signal });
  await res.body?.cancel();
  if (!res.ok) return result({ error: `http_${res.status}` });
  const etag = res.headers.get("etag");
  const modified = res.headers.get("last-modified");
  const length = res.headers.get("content-length");
  const parts = [etag, modified, length];
  let finalHost = url.hostname;
  try {
    if (res.url) finalHost = new URL(res.url).hostname;
  } catch { /* keep the original host */ }
  return result({
    // Nothing to compare: the database logs "unknown" (it would need a download and hash).
    seen: parts.some(Boolean) ? parts.map((p) => p ?? "").join(" | ") : null,
    detail: {
      etag, last_modified: modified, content_length: length && /^\d+$/.test(length) ? Number(length) : null,
      content_type: res.headers.get("content-type"), final_host: finalHost,
    },
  });
}

/** Never throws: network failures and timeouts come back as errors to record. */
export async function detect(s: Source, opts: DetectOptions = {}): Promise<Detection> {
  const f = opts.fetch ?? fetch;
  const signal = AbortSignal.timeout(opts.timeoutMs ?? 15_000);
  try {
    switch (s.kind) {
      case "github_release":
        return await github(s, f, opts.githubToken, signal);
      case "fdroid":
        return await fdroid(s, f, signal);
      case "url_rolling":
        return await rolling(s, f, signal);
      default:
        return result({ error: "unknown_kind" });
    }
  } catch (e) {
    return result({ error: e instanceof DOMException && e.name === "TimeoutError" ? "timeout" : "unreachable" });
  }
}

// ---- Inspect stage (roadmap PR 7, decision 0005) ----

/** The worker's refusals that won't change on a retry: the file itself is the problem. */
const FINAL_WORKER_ERRORS = new Set([
  "not_an_apk", "signature_invalid", "multiple_signers", "too_large", "url_invalid", "url_not_https", "url_blocked",
]);

const FACT_KEYS = [
  "package_name", "version_code", "version_name", "min_sdk", "cert_sha256", "file_sha256", "file_size", "label", "permissions",
] as const;

export interface WorkerVerdict {
  facts: Record<string, unknown> | null;
  error: string | null;
  final: boolean;
}

/**
 * Sorts the worker's /inspect answer into facts for record_tracker_inspection
 * (images left out), an error to retry later, or a final refusal.
 */
export function workerVerdict(status: number, body: unknown): WorkerVerdict {
  // deno-lint-ignore no-explicit-any
  const b: any = body && typeof body === "object" ? body : {};
  if (status === 200 && typeof b.file_sha256 === "string") {
    const facts: Record<string, unknown> = {};
    for (const k of FACT_KEYS) if (b[k] !== undefined) facts[k] = b[k];
    return { facts, error: null, final: false };
  }
  const code = typeof b.error === "string" && /^[a-z_]{1,40}$/.test(b.error) ? b.error : status ? `http_${status}` : "unreachable";
  return { facts: null, error: `worker:${code}`, final: FINAL_WORKER_ERRORS.has(code) };
}
