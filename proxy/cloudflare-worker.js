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
 *   MODEL_FAST / MODEL_BALANCED / MODEL_DEEP (Text)
 *                              Optional per-tier model IDs. Use these when a provider retires a
 *                              model, so no code change or app update is needed.
 */

const DASHSCOPE_UPSTREAM = "https://dashscope-intl.aliyuncs.com/compatible-mode/v1/chat/completions";
const OPENROUTER_UPSTREAM = "https://openrouter.ai/api/v1/chat/completions";
const GROQ_UPSTREAM = "https://api.groq.com/openai/v1/chat/completions";
const GEMINI_UPSTREAM = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";

// Google AI Studio keys (free tier). The "-latest" aliases follow Google's current Flash models,
// so model renames don't break the coach.
const GEMINI_MODEL_MAP = {
  "qwen-turbo": "gemini-flash-lite-latest",
  "qwen-plus": "gemini-flash-latest",
  "qwen-max": "gemini-flash-latest",
};

const OPENROUTER_MODEL_MAP = {
  "qwen-turbo": "qwen/qwen-2.5-7b-instruct:free",
  "qwen-plus": "qwen/qwen3-32b:free",
  "qwen-max": "qwen/qwen3-235b-a22b:free",
};

// Groq retired qwen3-32b and the llama-3.x models for free/developer tiers in mid-2026
// (console.groq.com/docs/deprecations, checked 2026-12-10). GPT-OSS are Groq's recommended replacements.
const GROQ_MODEL_MAP = {
  "qwen-turbo": "openai/gpt-oss-20b",
  "qwen-plus": "openai/gpt-oss-120b",
  "qwen-max": "openai/gpt-oss-120b",
};

// The app sends tier aliases; map them to the env override for that tier when set.
const TIER_ENV = { "qwen-turbo": "MODEL_FAST", "qwen-plus": "MODEL_BALANCED", "qwen-max": "MODEL_DEEP" };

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
  if (key.startsWith("AIza")) return GEMINI_UPSTREAM;
  return DASHSCOPE_UPSTREAM;
}

function resolveUpstreamModel(requestedModel, upstreamUrl, env) {
  const base = requestedModel || env.DEFAULT_MODEL || "qwen-plus";
  const tierOverride = TIER_ENV[base] && env[TIER_ENV[base]] ? env[TIER_ENV[base]].trim() : "";
  if (tierOverride) return tierOverride;
  const allowed = env.ALLOWED_MODELS
    ? env.ALLOWED_MODELS.split(",").map((m) => m.trim()).filter(Boolean)
    : null;

  let chosen = base;
  if (upstreamUrl.includes("openrouter.ai")) {
    chosen = OPENROUTER_MODEL_MAP[base] || (base.includes("/") ? base : (env.DEFAULT_MODEL || "qwen/qwen3-32b:free"));
  } else if (upstreamUrl.includes("groq.com")) {
    chosen = GROQ_MODEL_MAP[base] || (env.DEFAULT_MODEL || base);
  } else if (upstreamUrl.includes("generativelanguage.googleapis.com")) {
    chosen = GEMINI_MODEL_MAP[base] || (env.DEFAULT_MODEL || base);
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
          : upstreamUrl.includes("generativelanguage.googleapis.com")
            ? "gemini"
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
        {
          error:
            "AI Coach server isn't set up yet: the AI_API_KEY secret is missing on the Cloudflare Worker.",
          code: "missing_api_key",
        },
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

    const upstreamBody = {
      model,
      messages,
      stream: payload.stream !== false,
      max_tokens: Math.min(Number(payload.max_tokens) || 1024, 1500),
      temperature: typeof payload.temperature === "number" ? payload.temperature : 0.6,
    };
    // Reasoning models otherwise stream their hidden "thinking" into the chat.
    // GPT-OSS uses include_reasoning; other Groq reasoning models use reasoning_format.
    if (upstreamUrl.includes("groq.com")) {
      if (model.startsWith("openai/gpt-oss")) upstreamBody.include_reasoning = false;
      else if (model.startsWith("qwen/")) upstreamBody.reasoning_format = "hidden";
    }

    const upstreamResp = await fetch(upstreamUrl, {
      method: "POST",
      headers: upstreamHeaders,
      body: JSON.stringify(upstreamBody),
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
