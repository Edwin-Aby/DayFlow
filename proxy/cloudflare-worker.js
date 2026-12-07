/**
 * DayFlow Free AI Coach Proxy — Cloudflare Worker
 *
 * Deploy once on Cloudflare Workers (free tier: 100,000 requests/day) so every
 * DayFlow APK user can use Qwen via OpenRouter, Alibaba DashScope, or Groq
 * without embedding an API key in the APK.
 *
 * Environment Variables (Cloudflare Dashboard -> Settings -> Variables and Secrets):
 *   AI_API_KEY       (Secret)  Your OpenRouter (sk-or-...), Alibaba Model Studio, or Groq (gsk_...) key
 *   UPSTREAM_URL     (Text)    Optional override; auto-detected from AI_API_KEY prefix if omitted
 *   DEFAULT_MODEL    (Text)    Optional override (e.g. "qwen/qwen3-32b:free" or "qwen-plus")
 *   ALLOWED_MODELS   (Text)    Optional comma-separated allowlist
 */

const DASHSCOPE_UPSTREAM = "https://dashscope-intl.aliyuncs.com/compatible-mode/v1/chat/completions";
const OPENROUTER_UPSTREAM = "https://openrouter.ai/api/v1/chat/completions";
const GROQ_UPSTREAM = "https://api.groq.com/openai/v1/chat/completions";

const OPENROUTER_MODEL_MAP = {
  "qwen-turbo": "qwen/qwen-2.5-7b-instruct:free",
  "qwen-plus": "qwen/qwen3-32b:free",
  "qwen-max": "qwen/qwen3-235b-a22b:free",
};

const GROQ_MODEL_MAP = {
  "qwen-turbo": "llama-3.1-8b-instant",
  "qwen-plus": "qwen/qwen3-32b",
  "qwen-max": "llama-3.3-70b-versatile",
};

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

function resolveUpstreamUrl(env) {
  if (env.UPSTREAM_URL && env.UPSTREAM_URL.trim().length > 0) {
    return env.UPSTREAM_URL.trim();
  }
  const key = (env.AI_API_KEY || "").trim();
  if (key.startsWith("sk-or-")) return OPENROUTER_UPSTREAM;
  if (key.startsWith("gsk_")) return GROQ_UPSTREAM;
  return DASHSCOPE_UPSTREAM;
}

function resolveUpstreamModel(requestedModel, upstreamUrl, env) {
  const base = requestedModel || env.DEFAULT_MODEL || "qwen-plus";
  const allowed = env.ALLOWED_MODELS
    ? env.ALLOWED_MODELS.split(",").map((m) => m.trim()).filter(Boolean)
    : null;

  let chosen = base;
  if (upstreamUrl.includes("openrouter.ai")) {
    chosen = OPENROUTER_MODEL_MAP[base] || (base.includes("/") ? base : (env.DEFAULT_MODEL || "qwen/qwen3-32b:free"));
  } else if (upstreamUrl.includes("groq.com")) {
    chosen = GROQ_MODEL_MAP[base] || (env.DEFAULT_MODEL || base);
  }

  if (allowed && allowed.length > 0 && !allowed.includes(chosen)) {
    return env.DEFAULT_MODEL || allowed[0];
  }
  return chosen;
}

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }
    if (request.method === "GET") {
      const upstreamUrl = resolveUpstreamUrl(env);
      const provider = upstreamUrl.includes("openrouter.ai")
        ? "openrouter"
        : upstreamUrl.includes("groq.com")
          ? "groq"
          : "dashscope";
      return Response.json(
        {
          ok: true,
          service: "DayFlow Free AI Coach Proxy",
          configured: Boolean(env.AI_API_KEY && env.AI_API_KEY.trim().length > 0),
          provider,
          defaultModel: resolveUpstreamModel("", upstreamUrl, env),
        },
        { status: 200, headers: CORS_HEADERS }
      );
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

    const upstreamUrl = resolveUpstreamUrl(env);
    const requestedModel = typeof payload.model === "string" ? payload.model : "";
    const model = resolveUpstreamModel(requestedModel, upstreamUrl, env);

    const upstreamHeaders = {
      "Content-Type": "application/json",
      Authorization: `Bearer ${env.AI_API_KEY.trim()}`,
    };
    if (upstreamUrl.includes("openrouter.ai")) {
      upstreamHeaders["HTTP-Referer"] = "https://github.com/dayflow-app/dayflow";
      upstreamHeaders["X-Title"] = "DayFlow";
    }

    const upstreamResp = await fetch(upstreamUrl, {
      method: "POST",
      headers: upstreamHeaders,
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
