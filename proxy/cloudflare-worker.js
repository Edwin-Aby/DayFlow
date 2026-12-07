/**
 * DayFlow Free AI Coach Proxy — Cloudflare Worker
 *
 * Deploy once on Cloudflare Workers (free tier: 100,000 requests/day) so every
 * DayFlow APK user can use Qwen / OpenRouter / Groq without embedding an API key in the APK.
 *
 * Environment Variables (set via `wrangler secret put` or Cloudflare Dashboard -> Settings -> Variables):
 *   AI_API_KEY       (Secret)  Your Alibaba Model Studio (Qwen), OpenRouter, or Groq API key
 *   UPSTREAM_URL     (Text)    Optional. Default: https://dashscope-intl.aliyuncs.com/compatible-mode/v1/chat/completions
 *   DEFAULT_MODEL    (Text)    Optional. Default: qwen-plus
 *   ALLOWED_MODELS   (Text)    Optional comma-separated allowlist, e.g. "qwen-plus,qwen-turbo,qwen3-235b-a22b"
 */

const DEFAULT_UPSTREAM = "https://dashscope-intl.aliyuncs.com/compatible-mode/v1/chat/completions";
const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, X-DayFlow-Client",
};

// Lightweight per-isolate rate limiter (burst protection per client IP)
const ipWindows = new Map();
const WINDOW_MS = 60_000;
const MAX_REQUESTS_PER_WINDOW = 20;

function isRateLimited(ip) {
  const now = Date.now();
  const entry = ipWindows.get(ip);
  if (!entry || now - entry.start > WINDOW_MS) {
    ipWindows.set(ip, { start: now, count: 1 });
    return false;
  }
  entry.count += 1;
  return entry.count > MAX_REQUESTS_PER_WINDOW;
}

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }
    if (request.method !== "POST") {
      return Response.json({ error: "Method not allowed" }, { status: 405, headers: CORS_HEADERS });
    }
    if (!env.AI_API_KEY) {
      return Response.json(
        { error: "Server misconfigured: missing AI_API_KEY secret." },
        { status: 500, headers: CORS_HEADERS }
      );
    }

    const clientIp = request.headers.get("CF-Connecting-IP") || "unknown";
    if (isRateLimited(clientIp)) {
      return Response.json(
        { error: "Rate limit exceeded. Please wait a minute and retry." },
        { status: 429, headers: CORS_HEADERS }
      );
    }

    let payload;
    try {
      payload = await request.json();
    } catch {
      return Response.json({ error: "Invalid JSON body" }, { status: 400, headers: CORS_HEADERS });
    }

    const messages = Array.isArray(payload.messages) ? payload.messages.slice(-16) : [];
    if (messages.length === 0) {
      return Response.json({ error: "messages array is required" }, { status: 400, headers: CORS_HEADERS });
    }

    const requestedModel = typeof payload.model === "string" ? payload.model : (env.DEFAULT_MODEL || "qwen-plus");
    const allowed = env.ALLOWED_MODELS
      ? env.ALLOWED_MODELS.split(",").map((m) => m.trim()).filter(Boolean)
      : null;
    const model = allowed && allowed.length > 0 && !allowed.includes(requestedModel)
      ? (env.DEFAULT_MODEL || allowed[0])
      : requestedModel;

    const upstreamResp = await fetch(env.UPSTREAM_URL || DEFAULT_UPSTREAM, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${env.AI_API_KEY}`,
      },
      body: JSON.stringify({
        model,
        messages,
        stream: payload.stream !== false,
        max_tokens: Math.min(Number(payload.max_tokens) || 1024, 1500),
        temperature: typeof payload.temperature === "number" ? payload.temperature : 0.6,
      }),
    });

    const headers = new Headers(CORS_HEADERS);
    headers.set("Content-Type", upstreamResp.headers.get("Content-Type") || "text/event-stream");
    headers.set("Cache-Control", "no-cache");

    return new Response(upstreamResp.body, {
      status: upstreamResp.status,
      headers,
    });
  },
};
