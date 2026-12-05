# LUMORA AI CAMERA

**Tagline:** *Capture Reality. Enhance Naturally.*

Lumora AI Camera is a native Android computational photography application built with Kotlin, Jetpack Compose, CameraX, Room, and a hybrid AI engine combining a deterministic 17-stage **Natural Pro** non-generative image processing pipeline with on-device local analysis and protected **Firebase AI Logic** (`Firebase.ai` + App Check).

---

## 1. Non-Negotiable Product Guarantees

1. **100% Non-Destructive Dual-File Workflow**: Every photograph captured or enhanced saves the untouched original file (`lumora_originals/LUMORA_ORIG_*.jpg`) and the enhanced file (`lumora_enhanced/LUMORA_NATPRO_*.jpg`) separately.
2. **Deterministic Non-Generative Natural Pro Engine**: The core camera and photo editor never alter facial identity, scene geometry, body shape, or clothing, and never hallucinate objects or plastic skin textures.
3. **Reversible Enhancement (`0` to `100` Intensity)**: Setting intensity to `0%` outputs the untouched original photograph; `100%` applies the calibrated Smart HDR-inspired Natural Pro profile.
4. **Offline-First Resilience**: Camera capture, 17-stage Natural Pro enhancement, on-device facial skin protection, and the Before/After comparison editor work 100% offline.
5. **Separated Creative AI Lab**: Optional generative image synthesis and remixing (`gemini-nano-banana-2.1` and `gemini-3-pro-image` with `1K`/`2K`/`4K` sizes and `1:1` through `21:9` aspect ratios) are isolated inside the **Creative AI Lab** tab in AI Studio and gated behind explicit user consent.

---

## 2. Project Setup & Architecture

### Required SDKs & Toolchain
- **Compile / Target SDK**: Android API 36
- **Minimum SDK**: Android API 24
- **Language**: Kotlin 2.x with Jetpack Compose (Material 3)
- **Camera Stack**: CameraX (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`) + Camera2 `CameraCharacteristics` hardware querying
- **Persistence**: Room SQLite (`LumoraDatabase` v2 with `MIGRATION_1_2`) + Android `MediaStore`
- **Cloud AI Security**: Firebase AI Logic (`com.google.firebase:firebase-ai`) protected by Firebase App Check (`DebugAppCheckProviderFactory` in debug builds, `RecaptchaAppCheckProviderFactory` in release builds). No hardcoded API keys are stored in source code or `.env.example`.

### Documentation Index (`docs/`)
- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) — Clean Architecture layers, data flow, and state management
- [`docs/CAMERA_ENGINE.md`](docs/CAMERA_ENGINE.md) — CameraX capture pipeline and `CameraCapabilitiesRepository`
- [`docs/IMAGE_PROCESSING.md`](docs/IMAGE_PROCESSING.md) — 17-stage Natural Pro deterministic pipeline & tiled processing
- [`docs/AI_INTEGRATION.md`](docs/AI_INTEGRATION.md) — Local scene analyzer, Gemini structured JSON validation, high-thinking critique, and Creative AI Lab
- [`docs/DATABASE.md`](docs/DATABASE.md) — Room schema (`PhotoEntity`, `EditHistoryEntity`, `CameraSettingsEntity`, `AISettingsEntity`)
- [`docs/PRIVACY.md`](docs/PRIVACY.md) — Explicit cloud consent model, App Check attestation, and dual-file deletion
- [`docs/TESTING.md`](docs/TESTING.md) — Unit, Robolectric, and 9-scenario golden-image regression test suite
- [`docs/BUILD_AND_RELEASE.md`](docs/BUILD_AND_RELEASE.md) — Build, test, and APK generation commands

---

## 3. Build, Test & Installation Commands

```bash
# 1. Compile Debug APK
gradle assembleDebug

# 2. Run Unit & Robolectric Regression Tests (9 Photographic Scenarios + Room DB)
gradle :app:testDebugUnitTest
```
