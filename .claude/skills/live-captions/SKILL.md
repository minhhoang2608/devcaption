---
name: live-captions
description: How DevCaption's live captions work – LiveCaptionService (microphone foreground service), AudioRecord format, DeepgramSocket interim/final/speakers, CaptionQueue batching (3 s, 18/min), reconnect backoff, offline fallback, session and segment storage, and what can only be tested on a phone. Load for tickets touching Trực tiếp, the service, audio, Deepgram or transcripts.
---

# Live captions

## Flow

1. User taps **Bắt đầu** → request `RECORD_AUDIO` (and `POST_NOTIFICATIONS` on 13+); if denied, show the explanation screen.
2. Start `LiveCaptionService` with `startForeground(…, FOREGROUND_SERVICE_TYPE_MICROPHONE)`; ongoing notification with **Dừng** and **Tạm dừng** actions, icon `ic_notification`. Keep the screen on while the Trực tiếp screen is visible.
3. `AudioRecord`: `VOICE_RECOGNITION` source (fallback `MIC`), PCM 16-bit, mono, 16 kHz, 100 ms frames (3 200 bytes). A level meter (RMS) is exposed for the UI.
4. `FallbackSpeechEngine` picks the speech engine: `DeepgramSocket` (Nova-3) first, `SonioxSocket` when Deepgram is out of credit or its key fails, or when the user picked "Chỉ Soniox" (parameters and switch rules in `service-contracts`). Both implement `SpeechEngine` and produce the same interim / final / speaker events, so `CaptionQueue` and the UI do not know which one runs.
5. Interim results (`is_final=false`) → replace the single italic English line at the bottom. They never go to the LLM.
6. Final results (with `speaker` from diarization) → `CaptionQueue`.
7. `CaptionQueue` batches finals of **one speaker** for at most **3 s** (or until 3 sentences, a speaker change, `UtteranceEnd` or stop; exact rules in golden `caption-queue/`), then sends one translation request through `FallbackEngine` with the last 3 translated sentences as context, respecting the **18 calls/min** limiter. When a batch translates, the italic line is replaced by the Vietnamese sentences, each with its speaker.
8. Each translated sentence is saved as a `segment(sessionId, speaker, startMs, textEn, textVi, engine)`; the session row tracks `durationSec`, `llmCalls`, `offlineCalls`.
9. **Dừng** → flush the queue (translate what is left), close the socket with `CloseStream`, stop the service, save the session.

## Rules

- `LiveSession` (domain) owns the state machine: `Idle → Starting → Listening ⇄ Paused → Reconnecting → Stopping → Idle`. The service hosts it; the screen observes its `StateFlow`. The domain class has no Android imports so it is unit-tested with a `FakeSpeechEngine`.
- Reconnect after a socket failure: 1, 2, 4, 8 s, then keep trying every 8 s, while showing "Mất kết nối, đang thử lại". Keep the session, the transcript and the queue; audio during the gap is dropped, not buffered.
- Send a `KeepAlive` message every 8 s while paused, so Deepgram does not close the socket (it closes after ~10 s without audio).
- Fallback never stops captions: if the LLM is over the limit or failing, the batch goes to ML Kit and the sentences carry the "offline" label.
- "Tạm dừng khi tôi nói" pauses audio frames; speakers marked as "Tôi" are hidden from the caption list (still stored).
- Speaker colours: assign from a fixed palette in order of first appearance; names editable (table `speaker(sessionId, index, name, color)`).
- Count seconds per engine into `usage_day.deepgramSeconds` / `usage_day.sonioxSeconds` (UTC day).
- Switching from Deepgram to Soniox mid-session keeps the session, the transcript and the queue, shows "Đang dùng Soniox (dự phòng)" and never switches back within the session. Soniox is paid: never open a Soniox stream unless the mode and the failure rules call for it.
- Release `AudioRecord` and close the socket on every exit path, including the service being killed (`onDestroy`) and the user revoking the permission.

## Testing

- Unit: `LiveSession` + `CaptionQueue` with a fake speech engine, fake translator and virtual time (batching windows, 18/min, reconnect backoff, flush on stop). `DeepgramSocket` against `MockWebServer` WebSocket with recorded messages.
- E2E: `FakeSpeechEngine` replays `assets/e2e/live-session.json`; no microphone.
- Real device only: laptop speaker → phone mic quality, one hour in the background with the screen off, battery, the notification actions on the lock screen.
