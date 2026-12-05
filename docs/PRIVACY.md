# Privacy & Security Architecture — LUMORA AI CAMERA

1. **Zero Silent Uploads**: All camera captures and Natural Pro enhancements run 100% locally on the device by default.
2. **Explicit Cloud Processing Consent**: Cloud Gemini Scene Analysis, Deep Photographic Critique, and Creative AI Lab require the user's explicit consent toggle (`cloudAnalysisEnabled`).
3. **What Data Leaves the Device (When Consented)**: Only when the user explicitly taps *Gemini Tune*, *Run High-Thinking Optical Critique*, or *Remix Photo* with consent enabled does the app transmit a downsampled preview frame (`<= 1024px`, well under 20MB) over HTTPS to Firebase AI Logic.
4. **No Hardcoded API Keys**: Protected by Firebase App Check (`DebugAppCheckProviderFactory` in debug / `RecaptchaAppCheckProviderFactory` in release). No `GEMINI_API_KEY` is embedded in source code or APK resources.
5. **Least-Privilege Permissions**: Requests only `android.permission.CAMERA` at runtime and uses the zero-permission Android Photo Picker (`PickVisualMedia`) for importing external images.
