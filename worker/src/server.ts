// FreeSail APK ingest worker: reads its settings from the environment and
// serves app.ts (routes and rules are described there).
//
//   WORKER_SECRET        required, 32+ characters, shared with the ingest Edge Function
//   VIRUSTOTAL_API_KEY   optional; without it VirusTotal requests answer 503
//                        virustotal_not_configured and files stay "pending"
//   VT_DAILY_CAP         optional backstop, default 400 requests per UTC day
//   PORT, MAX_CONCURRENT, MAX_APK_MB, AAPT2, APKSIGNER, UNZIP

import http from "node:http";
import { createApp } from "./app.ts";
import { DEFAULT_LIMITS } from "./download.ts";
import { VirusTotal } from "./virustotal.ts";

const secret = process.env.WORKER_SECRET ?? "";
if (secret.length < 32) {
  console.error("WORKER_SECRET must be set to at least 32 characters.");
  process.exit(1);
}

const vt = new VirusTotal({
  apiKey: process.env.VIRUSTOTAL_API_KEY,
  dailyCap: Number(process.env.VT_DAILY_CAP ?? 400),
});
// Say whether it's set, never what it is.
console.log(JSON.stringify({ event: "config", virustotal: vt.configured ? "configured" : "not_configured" }));

const server = http.createServer(createApp({
  secret,
  maxConcurrent: Number(process.env.MAX_CONCURRENT ?? 2),
  limits: { ...DEFAULT_LIMITS, maxBytes: Number(process.env.MAX_APK_MB ?? 300) * 1024 * 1024 },
  tools: {
    aapt2: process.env.AAPT2 ?? "aapt2",
    apksigner: process.env.APKSIGNER ?? "apksigner",
    unzip: process.env.UNZIP ?? "unzip",
  },
  vt,
}));

const port = Number(process.env.PORT ?? 8080);
server.requestTimeout = 300_000;
server.listen(port, () => console.log(`worker listening on :${port}`));
