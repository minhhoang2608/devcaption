# Maestro flows

Flows target the **E2E build only** (fake engines, no network).

```bash
./gradlew assembleDebug -Pe2e=true
adb install -r app/build/outputs/apk/debug/app-debug.apk
maestro test .maestro/tabs.yaml   # one flow
maestro test .maestro             # all flows, as CI's e2e.yml does
```

`subflows/save-keys.yaml` saves dummy OpenRouter and Deepgram keys through Cài đặt. Flows that need the
Dịch or Trực tiếp screens run it right after `launchApp`, because those screens ask for the missing key
until it exists. It lives in a subfolder so `maestro test .maestro` does not run it on its own.

Stopping a live session that has captions opens the "Đã lưu phiên" sheet over the screen. Wait for a caption before stopping, so the sheet always comes, then run `subflows/close-saved-sheet.yaml`.

Flows that don't test key saving can instead launch with `arguments: {e2e_prefill_keys: "true"}`; the E2E build then pre-fills dummy keys (ignored outside E2E). Without it the key store starts empty.

Flows that test the speech failover launch with `arguments: {e2e_speech_scenario: "deepgram_quota"}` (Deepgram runs out of credit after the first caption, Soniox continues), `"deepgram_no_credit"` (Deepgram has no credit from the start; without a Soniox key the no-credit state shows) or `"network_drop"` (Deepgram drops once and reconnects after about 20 s; Soniox is never used). Without it the normal scripted conversation plays. Ignored outside the E2E build.

Flows that test the session summary use the fake summary of the E2E build, which answers at once. `arguments: {e2e_summary_scenario: "fail_once"}` makes the first summary fail with "no network" and every later one succeed (`live-summary-retry.yaml`). Without it every summary succeeds (`live-summary.yaml`). Ignored outside the E2E build.

Flows that open Dịch must launch with keys (`e2e_prefill_keys` or `save-keys`), and should wait for the first screen with `extendedWaitUntil` because a cold start after `clearState` can be slow on the CI emulator.

The E2E database starts with one saved session. `arguments: {e2e_empty_sessions: "true"}` removes the saved sessions at launch, for the empty Phiên họp part (`history-empty.yaml`). Ignored outside the E2E build.

Flows that open a top-bar action first (for example `action_settings`) should also launch with keys and wait for `screen_translate` before tapping.

The E2E build keeps its Room database on disk (`devcaption-e2e.db`), seeded once with the "Sprint planning" fixture. `clearState` wipes it, so flows start clean, but a plain `launchApp` after `stopApp` keeps the data (see `live-session-history.yaml`). The key store is still in memory, so relaunch with `e2e_prefill_keys`.

Flows never use `launchApp: clearState: true`. They start with `runFlow: subflows/reset-state.yaml` (`stopApp`, `clearState`, a short settle wait) and then a plain `launchApp`. With `clearState: true` the new process starts while the old task is still being removed and can be killed by it (logcat: `Killing …: remove task`), so the app never draws a frame. Flows that wait for `screen_translate` keep one bounded `stopApp` + `launchApp` recovery as a backstop only.

Text on a clickable card (for example `session_item_<id>`) lives on child nodes: the card node has the resource id but no text, so `{id: session_item_2, text: …}` never matches. Give the text its own `testTag` (for example `session_title_<id>`) and select that.

`arguments: {e2e_share_text: "…"}` stands in for "Share → DevCaption" and `{e2e_process_text: "…"}` for "DevCaption" in the text-selection menu, because Maestro cannot do either in another app. Ignored outside the E2E build.

Flows that translate a picture (`translate-image.yaml`) tap `translate_pick_image`: in the E2E build the button opens the fixture image straight away (`e2e://image/fixture`), because Maestro cannot drive the system picker or camera. The steps "Đang đọc chữ…" … "Đang dịch…" last under a second there, so the flows do not wait for them; `ImageProcessingCardTest` covers them. `arguments: {e2e_image_scenario: "EMPTY"}` gives an image without text (`translate-image-no-text.yaml`).

Swipe rows away with explicit `start`/`end` points (see `history-delete-undo.yaml`); `from: id` + direction starts at the row centre and drags less than half the row.

The Phiên họp list swipes (`session-delete-undo.yaml`) use `"90%, 55%"` → `"15%, 55%"`: a session row is about 84 px tall and its centre is near y 350 on the 320 × 640 px E2E screen.
