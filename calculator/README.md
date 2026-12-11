# Calculator — Neon Scientific

A native Android scientific calculator with a custom-drawn neon interface. It is offline-first and uses no third-party runtime libraries.

## Included

- Premium dark neon UI with three accent palettes and responsive portrait/landscape layouts.
- Scientific expressions: parentheses, precedence, unary signs, powers, percentages, factorials, implicit multiplication, constants, and previous-answer/memory values.
- Trigonometric, inverse-trigonometric, hyperbolic, logarithmic, exponential, square-root, cube-root, rounding, and absolute-value functions.
- DEG/RAD angle mode, calculation history, memory add/recall, result copy, and haptic key feedback.
- No network permission, analytics, ads, subscriptions, or external runtime assets.

## Build

Requires JDK 17, Android SDK Platform 35, Android Build Tools 35.0.0, and Gradle 8.9.

From this directory:

```bash
gradle assembleRelease
```

The unsigned release APK is written to `app/build/outputs/apk/release/app-release-unsigned.apk`.

## Signing

The repository workflow signs with the existing private keystore secrets:
`SIGNING_KEYSTORE_BASE64`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`, and `SIGNING_STORE_PASSWORD`.
The keystore is never stored in this repository. The workflow runs zipalign and verifies the resulting APK using Android's official `apksigner`.
