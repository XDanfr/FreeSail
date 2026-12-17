// VirusTotal, from the worker only. The API key lives in this process's
// environment (VIRUSTOTAL_API_KEY) and is sent only to VirusTotal itself, in a
// header, over https. It is never logged, never put in a URL, and never
// returned to a caller.
//
// The database decides how many requests may be made (take_scan_quota /
// take_tracker_scan_quota, decision 0003): the Edge Function takes quota
// before every call here. The daily cap below is only a backstop in case the
// worker secret is ever misused: it resets when the process restarts.

import { WorkerError } from "./errors.ts";

export const VT = "https://www.virustotal.com/api/v3";
const SHA256 = /^[0-9a-f]{64}$/;

export interface Stats { malicious: number; suspicious: number; harmless: number; undetected: number }
export interface Lookup { status: number; stats?: Stats }

export interface VirusTotalOptions {
  apiKey: string | undefined;
  fetch?: typeof fetch;
  dailyCap?: number;
  now?: () => Date;
}

// The key is sent along, so only ever to VirusTotal itself, over https.
export function virusTotalUrl(raw: unknown): URL {
  let url: URL | null = null;
  try {
    url = new URL(String(raw));
  } catch { /* handled below */ }
  // VirusTotal's own examples are http://, so upgrade.
  if (url?.protocol === "http:" && !url.port) url.protocol = "https:";
  if (!url || url.protocol !== "https:" || !(url.hostname === "virustotal.com" || url.hostname.endsWith(".virustotal.com")) || url.port || url.username || url.password) {
    throw new WorkerError("bad_request", `Not a VirusTotal upload address: ${url ? `${url.protocol}//${url.host}` : "unreadable"}`, 400);
  }
  return url;
}

export function sha256Param(raw: unknown): string {
  if (typeof raw !== "string" || !SHA256.test(raw)) throw new WorkerError("bad_request", "sha256 must be 64 lowercase hex characters.", 400);
  return raw;
}

const num = (v: unknown) => (typeof v === "number" && Number.isFinite(v) && v >= 0 ? v : 0);

export class VirusTotal {
  readonly #key: string;
  readonly #fetch: typeof fetch;
  readonly #cap: number;
  readonly #now: () => Date;
  #day = "";
  #used = 0;

  constructor(opts: VirusTotalOptions) {
    this.#key = (opts.apiKey ?? "").trim();
    this.#fetch = opts.fetch ?? fetch;
    this.#cap = opts.dailyCap ?? 400;
    this.#now = opts.now ?? (() => new Date());
  }

  /** A key is set. Says nothing about whether VirusTotal accepts it. */
  get configured(): boolean {
    return this.#key.length > 0;
  }

  /** Requests made today (UTC), by this process. */
  get usedToday(): number {
    this.#rollDay();
    return this.#used;
  }

  #rollDay() {
    const day = this.#now().toISOString().slice(0, 10);
    if (day !== this.#day) { this.#day = day; this.#used = 0; }
  }

  // Count one request, or refuse before sending anything.
  #take() {
    if (!this.configured) throw new WorkerError("virustotal_not_configured", "VirusTotal is not configured on the worker.", 503);
    this.#rollDay();
    if (this.#used >= this.#cap) throw new WorkerError("virustotal_quota", "The worker's daily VirusTotal limit is reached.", 429);
    this.#used++;
  }

  #headers(): Record<string, string> {
    return { "x-apikey": this.#key };
  }

  /**
   * The file's report: VirusTotal's HTTP status, and its engine counts when it
   * has a report (200). 404 = VirusTotal has never seen the file. Only these
   * counts leave the worker; nothing else from VirusTotal's answer.
   */
  async lookup(sha256: string): Promise<Lookup> {
    sha256Param(sha256);
    this.#take();
    let res: Response;
    try {
      res = await this.#fetch(`${VT}/files/${sha256}`, { headers: this.#headers(), redirect: "error", signal: AbortSignal.timeout(15_000) });
    } catch {
      throw new WorkerError("virustotal_unreachable", "VirusTotal did not answer.", 502);
    }
    if (res.status !== 200) {
      await res.body?.cancel();
      return { status: res.status };
    }
    const body: any = await res.json().catch(() => null);
    const s = body?.data?.attributes?.last_analysis_stats ?? {};
    return { status: 200, stats: { malicious: num(s.malicious), suspicious: num(s.suspicious), harmless: num(s.harmless), undetected: num(s.undetected) } };
  }

  /** A one-time address to send a file to (up to 650 MB). */
  async uploadUrl(): Promise<URL> {
    this.#take();
    let res: Response;
    try {
      res = await this.#fetch(`${VT}/files/upload_url`, { headers: this.#headers(), redirect: "error", signal: AbortSignal.timeout(15_000) });
    } catch {
      throw new WorkerError("virustotal_unreachable", "VirusTotal did not answer.", 502);
    }
    const body: any = res.ok ? await res.json().catch(() => null) : (await res.body?.cancel(), null);
    if (typeof body?.data !== "string") throw new WorkerError("scan_upload_failed", `VirusTotal answered HTTP ${res.status}.`, 502);
    return virusTotalUrl(body.data);
  }

  /** Sends a file (a FormData with it) to an address from uploadUrl(). */
  async submit(uploadUrl: URL, form: FormData): Promise<void> {
    this.#take();
    let res: Response;
    try {
      res = await this.#fetch(virusTotalUrl(uploadUrl.href), {
        method: "POST", body: form, headers: this.#headers(), redirect: "error", signal: AbortSignal.timeout(280_000),
      });
    } catch {
      throw new WorkerError("scan_upload_failed", "VirusTotal did not accept the file.", 502);
    }
    await res.body?.cancel();
    if (!res.ok) throw new WorkerError("scan_upload_failed", `VirusTotal answered HTTP ${res.status}.`, 502);
  }
}
