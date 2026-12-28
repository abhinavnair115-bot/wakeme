# WakeMe

**100% free, open-source (MIT), zero-ad, zero-`INTERNET` mission-based Android alarm clock.**

WakeMe's specialty is **fully customizable wake-up tasks** — choose **By Amount** (reps, problems, steps, phrases) OR **By Time** (seconds countdown) for almost every task, stack up to **5 tasks in sequence** on a single alarm, and practice any task before you go to sleep.

## Why WakeMe Exists

Popular mission-based alarm apps frequently draw complaints about:
- Aggressive subscriptions and ads popping up at wake-up or snooze time
- Heavy background battery drain and excessive mobile data usage
- Alarms silently failing or ringing without sound
- Uncustomizable or paywalled wake-up missions

WakeMe removes all of those — **no subscriptions, no ads, no accounts, and no `INTERNET` permission.**

## Signature Specialty: 8 Free Wake-Up Tasks (Amount OR Time!)

Every task supports custom **Amount** OR custom **Duration (10s–300s)** plus **Practice Mode**:

| Task | By Amount | By Time | Extra Customization |
|---|---|---|---|
| **Math** | `1–20` problems | `10s–300s` | `Easy` / `Normal` / `Hard` / `Expert` |
| **Typing** | `1–10` phrases | `10s–300s` | Custom phrase + paste protection |
| **Walk Steps** | `5–250` steps | `10s–300s` | Real accelerometer step detector; timer pauses if idle |
| **Squats** | `3–80` reps | `10s–300s` | Vertical impulse peak counter; timer pauses if idle |
| **Shake** | `5–150` shakes | `10s–300s` | Adjustable sensitivity (`Easy`–`Expert`) |
| **Memory Tiles** | `1–10` rounds | `10s–300s` | `3×3` or `4×4` non-repeating pattern recall |
| **Color Match** | `2–30` matches | `10s–300s` | Stroop ink-vs-word challenge |
| **Photo Match** | 1 photo | — | Offline 16×16 normalized grayscale similarity match (no permanent `CAMERA` permission required) |

Stack up to 5 tasks per alarm (e.g., `Math 3 problems → Walk 45s → Typing 2 phrases`) or apply one-tap combos (`Gentle Wake`, `Heavy Sleeper`, `Athlete (Timed)`, `Brain Boost`).

## Additional Features (All Free)

- **Interactive Sunrise Launch Screen** — 60fps Canvas sunrise, rotating dawn dial, touch-drag sun glow, chime ripples, and 1-tap `Skip`.
- **Reliable OS-Native Alarm Engine** — `AlarmManager.setAlarmClock`, `BOOT_COMPLETED` / `TIME_SET` / `TIMEZONE_CHANGED` / `MY_PACKAGE_REPLACED` rescheduling, DND-bypassing `USAGE_ALARM` audio, gradual fade-in (`0s/15s/30s/60s`), strict volume guard, vibration, and an offline synthesized fallback tone so alarms never ring silently.
- **Reliability Diagnostics Card** — Shows live Exact Alarm and Battery Optimization status with 1-tap settings fix, plus **`Test Ring (10s)`** and Quick Nap chips (`10m`–`60m`).
- **Wake-Up Check** — Optional `+5m / +10m / +15m` follow-up check after dismissing to make sure you didn't fall back asleep.
- **Offline Sleep Sound Mixer** — Procedurally synthesized Brown Noise, Pink Noise, White Noise, Soft Rain, and Ocean Waves with volume slider and auto-off timer. Zero giant audio bundles, zero streaming.
- **Local Wake Streak & History** — Tracks streak days, total wakes, and average dismiss time locally on your device.
- **Custom Local Audio Picker** — Pick any audio file on your phone via SAF for your alarm ringtone.

## Privacy & Security

- **Zero `INTERNET` permission** — 100% offline, zero ads, zero telemetry, zero background data usage.
- **No permanent `CAMERA` or `RECORD_AUDIO` permission** — Photo Match invokes the system camera intent on demand.
- `allowBackup="false"`, `dataExtractionRules`, and `fullBackupContent` exclude all data from cloud backups and transfers.
- Canonical-path guard on saved reference photos.

## Build from Source

Requires JDK 17–21, Gradle 8.8, and Android SDK 35 (`compileSdk = 35`, `minSdk = 26`).

```bash
gradle testDebugUnitTest lintDebug assembleRelease --no-daemon
```

## Notes

- Release APK is signed with the standard Android debug keystore for instant sideloading.
- Planned roadmap: optional offline QR/barcode scanner mission (pure Java decoder without Play Services).
- Licensed under the [MIT License](LICENSE). Independent open-source project; verify trademark availability before redistributing on public app stores.
