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
- Close codes: `1000` normal; `1008` bad request / auth (show "Kiểm tra API key Deepgram", no reconnect); `1011` and network errors → reconnect with backoff.

## ML Kit Translation (offline)

- `TranslatorOptions(source = ENGLISH, target = VIETNAMESE)` (and the reverse for VI→EN). Download with `DownloadConditions.requireWifi()` from Cài đặt; show progress; delete from Cài đặt.
- Wrapped by `OfflineTranslator` with `suspend fun translate(text: String): String` so it can be faked.

## Soniox (later, paid fallback for speech)

Not in v1. When a ticket adds it, it implements `SpeechEngine` like `DeepgramSocket` and is chosen in Cài đặt.

## API keys

- Stored by `KeyStore`: AES-256-GCM key in Android Keystore (`setUserAuthenticationRequired(false)`), ciphertext + IV in DataStore. One entry per service.
- The key value never appears in logs, exceptions, `toString()`, crash text, screenshots of Cài đặt (show `sk-…abcd`), or tests.
- "Kiểm tra" button: OpenRouter → `GET /api/v1/key`; Deepgram → `GET https://api.deepgram.com/v1/projects`. Both only check for HTTP 200.

## Fakes

| Real               | Unit tests                           | E2E build                       |
| ------------------ | ------------------------------------ | ------------------------------- |
| `OpenRouterClient` | `MockWebServer` + fixtures           | `FakeTranslateEngine`           |
| `DeepgramSocket`   | `MockWebServer` WebSocket + fixtures | `FakeSpeechEngine`              |
| `MlKitTranslator`  | `FakeOfflineTranslator`              | `FakeOfflineTranslator`         |
| `KeyStore`         | `InMemoryKeyStore`                   | `InMemoryKeyStore` (pre-filled) |
