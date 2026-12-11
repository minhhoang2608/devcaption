# Maestro flows

Flows target the **E2E build only** (fake engines, no network).

```bash
./gradlew assembleDebug -Pe2e=true
adb install -r app/build/outputs/apk/debug/app-debug.apk
maestro test .maestro/tabs.yaml   # one flow
maestro test .maestro             # all flows, as CI's e2e.yml does
```

`subflows/save-keys.yaml` saves dummy OpenRouter and Deepgram keys through Cài đặt. Flows that need the
Dịch or Trực tiếp screens run it right after `launchApp`, because those screens show the no-key guide
until the keys exist. It lives in a subfolder so `maestro test .maestro` does not run it on its own.

Flows that don't test key saving can instead launch with `arguments: {e2e_prefill_keys: "true"}`; the E2E build then pre-fills dummy keys (ignored outside E2E). Without it the key store starts empty.

Flows that test the speech failover launch with `arguments: {e2e_speech_scenario: "deepgram_quota"}` (Deepgram runs out of credit after the first caption, Soniox continues) or `"network_drop"` (Deepgram drops once and reconnects after about 20 s; Soniox is never used). Without it the normal scripted conversation plays. Ignored outside the E2E build.

Flows that open Dịch must launch with keys (`e2e_prefill_keys` or `save-keys`), and should wait for the first screen with `extendedWaitUntil` because a cold start after `clearState` can be slow on the CI emulator.

Flows that open a top-bar action first (for example `action_settings`) should also launch with keys and wait for `screen_translate` before tapping.

The E2E build keeps its Room database on disk (`devcaption-e2e.db`), seeded once with the "Sprint planning" fixture. `clearState` wipes it, so flows start clean, but a plain `launchApp` after `stopApp` keeps the data (see `live-session-history.yaml`). The key store is still in memory, so relaunch with `e2e_prefill_keys`.

Flows that start with `launchApp: clearState: true` also add one bounded recovery (`stopApp` + `launchApp` when `screen_translate` is not visible). On the CI emulator the new process can be killed right after `clearState` by the removal of the old task (logcat: `Killing …: remove task`), so the app never draws a frame.
