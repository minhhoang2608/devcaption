---
name: service-contracts
description: The external service contracts DevCaption codes against – OpenRouter chat completions (request, response, errors, headers), Deepgram Nova-3 streaming WebSocket (query parameters, messages, close codes), ML Kit Translation, and the API key storage rule – plus how to fake each one in tests and E2E. Load when building or testing a client, or when a ticket quotes a contract.
---

# Service contracts

There is no DevCaption backend. The app calls these services directly with keys the user typed in Cài đặt. Never call them from a test.

## OpenRouter (LLM translation)

- `POST https://openrouter.ai/api/v1/chat/completions`
- Headers: `Authorization: Bearer <key>`, `Content-Type: application/json`, `X-Title: DevCaption`.
- Request:

```json
{
  "model": "<chosen>:free",
  "messages": [
    { "role": "system", "content": "<prompt rules>" },
    { "role": "user", "content": "<masked text>" }
  ],
  "temperature": 0.2,
  "max_tokens": 2048,
  "stream": false
}
```

- Response: `choices[0].message.content` is the translation; `model` is the model that answered; `usage` may be absent on free models. Treat an empty `choices` or empty content as an error.
- Errors: `429` (rate limit or daily free quota), `402` (no credit), `401` (bad key → tell the user to check the key, no retry), `5xx` and `408`/timeouts → try the next model once, then offline. Error bodies look like `{"error":{"code":429,"message":"…"}}`.
- Model list for Cài đặt: `GET https://openrouter.ai/api/v1/models`, keep ids ending in `:free`. Cache for a day.
- Timeout: `callTimeout(6, SECONDS)` for translation calls.

## Deepgram (speech to text, streaming)

- `wss://api.deepgram.com/v1/listen?model=nova-3&language=en&encoding=linear16&sample_rate=16000&channels=1&interim_results=true&diarize=true&smart_format=true&punctuate=true&endpointing=300&utterance_end_ms=1000` plus one `keyterm=<term>` per glossary term (max 100, URL-encoded).
- Header: `Authorization: Token <key>`.
- Send: binary frames of raw PCM; text `{"type":"KeepAlive"}` while paused; `{"type":"CloseStream"}` to finish.
- Receive (text JSON):
  - `{"type":"Results","is_final":false,…,"channel":{"alternatives":[{"transcript":"…","words":[…]}]}}` → interim line.
  - `is_final: true` → final; speaker from `words[i].speaker` (take the most frequent speaker in the sentence). `start` and `duration` in seconds.
  - `{"type":"UtteranceEnd"}` → push what is pending in the queue.
  - `{"type":"Metadata"}` → ignore (log the request id in debug builds).
- Close codes: `1000` normal; `1008` bad request / auth (show "Kiểm tra API key Deepgram", no reconnect; in mode Tự động this triggers the Soniox fallback). HTTP `401`/`402`/`403` on the upgrade (bad key, no credit) also trigger it; `1011` and network errors → reconnect with backoff.

## ML Kit Translation (offline)

- `TranslatorOptions(source = ENGLISH, target = VIETNAMESE)` (and the reverse for VI→EN). Download with `DownloadConditions.requireWifi()` from Cài đặt; show progress; delete from Cài đặt.
- Wrapped by `OfflineTranslator` with `suspend fun translate(text: String): String` so it can be faked.

## Soniox (speech to text, streaming; backup for Deepgram, F-19)

Soniox is paid, so it only runs when Deepgram cannot (mode "Tự động") or when the user picks "Chỉ Soniox". `SonioxSocket` implements `SpeechEngine` like `DeepgramSocket`; `FallbackSpeechEngine` chooses between them. Contract read from docs.soniox.com on 2026-12-09; confirm against the live docs when implementing and fix this section in the same PR if it differs.

- Endpoint: `wss://stt-rt.soniox.com/transcribe-websocket`. Auth: header `Authorization: Bearer <key>` (the `api_key` field of the start message is deprecated and stops working on 2027-01-15, so do not use it).
- First message (text frame), then audio as binary frames of raw PCM (same 100 ms frames as Deepgram):
  `{"model":"stt-rt-v6","audio_format":"pcm_s16le","sample_rate":16000,"num_channels":1,"language_hints":["en"],"enable_speaker_diarization":true,"context":{"terms":["<glossary term>", …]}}`
  Keep the model id in one constant (the docs retire old ids; `stt-rt-v5` is removed on 2026-12-15). Do not enable endpoint detection by default: Soniox says it lowers diarization accuracy. `CaptionQueue` already ends batches by time, speaker change and stop.
- Receive (text JSON): `{"tokens":[{"text","start_ms","end_ms","confidence","is_final","speaker"}],"final_audio_proc_ms","total_audio_proc_ms"}`.
  - Non-final tokens are provisional and re-sent: each response's non-final tokens **replace** the previous ones (the italic interim line). Never send them to the LLM.
  - Final tokens arrive once, never repeated: append them. Build sentences from final tokens (split on sentence-ending punctuation, a speaker change, or an `<end>` token if it ever appears); `speaker` is a string such as `"1"` per token, take the most frequent in a sentence.
  - `{"finished":true,"tokens":[]}` after a graceful finish; the server then closes.
- Finish: send an **empty text frame**, keep reading until `finished: true`. Keep-alive while paused: `{"type":"keepalive"}` (no reply); idle timeout is 20 s by default (error 408), so send it at least every 8 s like Deepgram. Optional `{"type":"ping","id":1}` → `{"type":"pong","id":1}`.
- Errors: `{"tokens":[],"error_code":…,"error_type":"…","error_message":"…"}` then the server closes. Branch on `error_type`, never on the message text: `401` `unauthenticated` (bad key → "Kiểm tra API key Soniox", no retry); `402` `organization_balance_exhausted` / `organization_monthly_budget_exhausted` / `project_monthly_budget_exhausted` (out of credit → tell the user, do not retry); `429` `limit_exceeded` / `max_concurrent_connections_reached` (back off, then surface); `403` `permission_denied`; `408` `request_timeout`; `413` `max_duration_reached` (a stream lasts at most 300 minutes: open a new one and keep the session); `500`/`503` → reconnect with backoff.
- "Kiểm tra" button: open the WebSocket with the key, send the start message and close with an empty frame; success means no `error_*` response. It must never send real audio.
- You are billed for the whole stream duration, including silence, so close the stream when the session stops and when the Soniox engine is no longer selected.

### Choosing the engine (`FallbackSpeechEngine`)

- Mode "Tự động": start with Deepgram. Switch to Soniox, inside the same `LiveSession`, when Deepgram reports it cannot be used: HTTP `401`/`402`/`403` on the WebSocket upgrade, or a close with code `1008`/an auth or insufficient-credit error. Ordinary network failures only reconnect the same engine (1, 2, 4, 8 s).
- No Soniox key, or Soniox also fails with 401/402 → stop with a clear message and a button to Cài đặt (never hang). The session and transcript stay.
- Once switched, stay on Soniox for the rest of the session; the next session tries Deepgram first. The status bar shows "Đang dùng Soniox (dự phòng)".
- Count seconds per engine: `usage_day.deepgramSeconds` and `usage_day.sonioxSeconds`.

## API keys

- Stored by `KeyStore`: AES-256-GCM key in Android Keystore (`setUserAuthenticationRequired(false)`), ciphertext + IV in DataStore. One entry per service.
- The key value never appears in logs, exceptions, `toString()`, crash text, screenshots of Cài đặt (show `sk-…abcd`), or tests.
- "Kiểm tra" button: OpenRouter → `GET /api/v1/key`; Deepgram → `GET https://api.deepgram.com/v1/projects` (both only check for HTTP 200); Soniox → a short WebSocket handshake as described in its section.

## Fakes

| Real               | Unit tests                           | E2E build                       |
| ------------------ | ------------------------------------ | ------------------------------- |
| `OpenRouterClient` | `MockWebServer` + fixtures           | `FakeTranslateEngine`           |
| `DeepgramSocket`   | `MockWebServer` WebSocket + fixtures | `FakeSpeechEngine`              |
| `SonioxSocket`     | `MockWebServer` WebSocket + fixtures | `FakeSpeechEngine`              |
| `MlKitTranslator`  | `FakeOfflineTranslator`              | `FakeOfflineTranslator`         |
| `KeyStore`         | `InMemoryKeyStore`                   | `InMemoryKeyStore` (pre-filled) |
