# Maestro flows

Flows target the **E2E build only** (fake engines, no network).

```bash
./gradlew assembleDebug -Pe2e=true
adb install -r app/build/outputs/apk/debug/app-debug.apk
maestro test .maestro/tabs.yaml   # one flow
maestro test .maestro             # all flows, as CI's e2e.yml does
```
